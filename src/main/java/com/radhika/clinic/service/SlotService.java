package com.radhika.clinic.service;

import com.radhika.clinic.config.ClinicProperties;
import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.AppointmentStatus;
import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.ServiceOffering;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.domain.WorkingHours;
import com.radhika.clinic.dto.Dtos.SlotResponse;
import com.radhika.clinic.exception.NotFoundException;
import com.radhika.clinic.repository.AppointmentRepository;
import com.radhika.clinic.repository.ServiceOfferingRepository;
import com.radhika.clinic.repository.UserRepository;
import com.radhika.clinic.repository.WorkingHoursRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates bookable slots from a staff member's working hours.
 * Working hours are stored as local clinic time; slots are returned as UTC instants.
 */
@Service
public class SlotService {

    private final WorkingHoursRepository workingHoursRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserRepository userRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final ClinicProperties properties;

    public SlotService(WorkingHoursRepository workingHoursRepository, AppointmentRepository appointmentRepository,
                       UserRepository userRepository, ServiceOfferingRepository serviceRepository,
                       ClinicProperties properties) {
        this.workingHoursRepository = workingHoursRepository;
        this.appointmentRepository = appointmentRepository;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> availableSlots(Long staffId, Long serviceId, LocalDate date) {
        User staff = userRepository.findById(staffId)
            .filter(u -> u.getRole() == Role.STAFF)
            .orElseThrow(() -> new NotFoundException("Staff member not found"));
        ServiceOffering service = serviceRepository.findById(serviceId)
            .filter(ServiceOffering::isActive)
            .orElseThrow(() -> new NotFoundException("Service not found"));

        ZoneId zone = ZoneId.of(properties.timezone());
        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant();
        List<Appointment> booked = appointmentRepository.findInRange(
            staffId, AppointmentStatus.BOOKED, dayStart, dayEnd);
        Instant now = Instant.now();

        return generateSlots(staff, service, date).stream()
            .filter(s -> s.start().isAfter(now))
            .filter(s -> booked.stream().noneMatch(a ->
                a.getStartTime().isBefore(s.end()) && a.getEndTime().isAfter(s.start())))
            .toList();
    }

    /** True if the start instant is exactly on the slot grid inside the staff member's working hours. */
    public boolean isBookableSlot(User staff, ServiceOffering service, Instant start) {
        LocalDate date = start.atZone(ZoneId.of(properties.timezone())).toLocalDate();
        return generateSlots(staff, service, date).stream().anyMatch(s -> s.start().equals(start));
    }

    /** All slots of the day, ignoring existing bookings. Slot length equals the service duration. */
    List<SlotResponse> generateSlots(User staff, ServiceOffering service, LocalDate date) {
        ZoneId zone = ZoneId.of(properties.timezone());
        Duration length = Duration.ofMinutes(service.getDurationMinutes());
        List<SlotResponse> slots = new ArrayList<>();
        for (WorkingHours window : workingHoursRepository
                .findByStaffIdAndDayOfWeek(staff.getId(), date.getDayOfWeek().getValue())) {
            ZonedDateTime cursor = ZonedDateTime.of(date, window.getStartTime(), zone);
            ZonedDateTime windowEnd = ZonedDateTime.of(date, window.getEndTime(), zone);
            while (!cursor.plus(length).isAfter(windowEnd)) {
                slots.add(new SlotResponse(cursor.toInstant(), cursor.plus(length).toInstant()));
                cursor = cursor.plus(length);
            }
        }
        return slots;
    }
}
