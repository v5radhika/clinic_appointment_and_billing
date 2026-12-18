package com.radhika.clinic.service;

import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.AppointmentStatus;
import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.ServiceOffering;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.dto.Dtos.AppointmentResponse;
import com.radhika.clinic.dto.Dtos.BookRequest;
import com.radhika.clinic.exception.BadRequestException;
import com.radhika.clinic.exception.ConflictException;
import com.radhika.clinic.exception.NotFoundException;
import com.radhika.clinic.repository.AppointmentRepository;
import com.radhika.clinic.repository.ServiceOfferingRepository;
import com.radhika.clinic.repository.UserRepository;
import java.time.Duration;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final SlotService slotService;
    private final InvoiceService invoiceService;

    public AppointmentService(AppointmentRepository appointmentRepository, UserRepository userRepository,
                              ServiceOfferingRepository serviceRepository, SlotService slotService,
                              InvoiceService invoiceService) {
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.slotService = slotService;
        this.invoiceService = invoiceService;
    }

    /**
     * Double-booking protection has three layers:
     * 1. a row lock on the staff member serialises concurrent bookings for that person;
     * 2. an overlap query rejects any intersecting BOOKED appointment;
     * 3. a partial unique index in the database is the last line of defence.
     */
    @Transactional
    public AppointmentResponse book(String customerEmail, BookRequest request) {
        User customer = userRepository.findByEmail(customerEmail)
            .orElseThrow(() -> new NotFoundException("Customer not found"));
        User staff = userRepository.findByIdForUpdate(request.staffId())
            .filter(u -> u.getRole() == Role.STAFF)
            .orElseThrow(() -> new NotFoundException("Staff member not found"));
        ServiceOffering service = serviceRepository.findById(request.serviceId())
            .filter(ServiceOffering::isActive)
            .orElseThrow(() -> new NotFoundException("Service not found"));

        Instant start = request.startTime();
        if (!start.isAfter(Instant.now())) {
            throw new BadRequestException("Appointment must be in the future");
        }
        if (!slotService.isBookableSlot(staff, service, start)) {
            throw new BadRequestException("Requested time is not an available slot for this staff member");
        }
        Instant end = start.plus(Duration.ofMinutes(service.getDurationMinutes()));
        if (appointmentRepository.existsOverlap(staff.getId(), AppointmentStatus.BOOKED, start, end)) {
            throw new ConflictException("This slot is already booked");
        }

        Appointment appointment = new Appointment();
        appointment.setCustomer(customer);
        appointment.setStaff(staff);
        appointment.setService(service);
        appointment.setStartTime(start);
        appointment.setEndTime(end);
        try {
            return toResponse(appointmentRepository.saveAndFlush(appointment));
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("This slot is already booked");
        }
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> myAppointments(String email, Pageable pageable) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return appointmentRepository.findByCustomer(user.getId(), pageable)
            .map(AppointmentService::toResponse);
    }

    @Transactional
    public AppointmentResponse cancel(Long appointmentId, String callerEmail) {
        Appointment a = load(appointmentId);
        User caller = userRepository.findByEmail(callerEmail).orElseThrow();
        boolean owner = a.getCustomer().getId().equals(caller.getId());
        if (!owner && caller.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Not allowed to cancel this appointment");
        }
        if (a.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only BOOKED appointments can be cancelled");
        }
        a.setStatus(AppointmentStatus.CANCELLED);
        return toResponse(a);
    }

    /** Marks the visit as done and issues the invoice in the same transaction. */
    @Transactional
    public AppointmentResponse complete(Long appointmentId, String callerEmail) {
        Appointment a = load(appointmentId);
        User caller = userRepository.findByEmail(callerEmail).orElseThrow();
        boolean assignedStaff = a.getStaff().getId().equals(caller.getId());
        if (!assignedStaff && caller.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Only the assigned staff member or an admin can complete this");
        }
        if (a.getStatus() != AppointmentStatus.BOOKED) {
            throw new BadRequestException("Only BOOKED appointments can be completed");
        }
        if (Instant.now().isBefore(a.getStartTime())) {
            throw new BadRequestException("Cannot complete an appointment before it starts");
        }
        a.setStatus(AppointmentStatus.COMPLETED);
        invoiceService.issueFor(a);
        return toResponse(a);
    }

    private Appointment load(Long id) {
        return appointmentRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Appointment not found"));
    }

    static AppointmentResponse toResponse(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getCustomer().getName(), a.getStaff().getName(),
            a.getService().getName(), a.getStartTime(), a.getEndTime(), a.getStatus().name());
    }
}
