package com.radhika.clinic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.AppointmentStatus;
import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.ServiceOffering;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.dto.Dtos.AppointmentResponse;
import com.radhika.clinic.dto.Dtos.BookRequest;
import com.radhika.clinic.exception.BadRequestException;
import com.radhika.clinic.exception.ConflictException;
import com.radhika.clinic.repository.AppointmentRepository;
import com.radhika.clinic.repository.ServiceOfferingRepository;
import com.radhika.clinic.repository.UserRepository;
import com.radhika.clinic.service.AppointmentService;
import com.radhika.clinic.service.InvoiceService;
import com.radhika.clinic.service.SlotService;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock AppointmentRepository appointmentRepository;
    @Mock UserRepository userRepository;
    @Mock ServiceOfferingRepository serviceRepository;
    @Mock SlotService slotService;
    @Mock InvoiceService invoiceService;

    AppointmentService service;
    User customer;
    User staff;
    ServiceOffering offering;
    Instant start;

    @BeforeEach
    void setUp() {
        service = new AppointmentService(appointmentRepository, userRepository, serviceRepository,
            slotService, invoiceService);

        customer = new User();
        customer.setId(1L);
        customer.setName("Asha");
        customer.setEmail("asha@example.com");
        customer.setRole(Role.CUSTOMER);

        staff = new User();
        staff.setId(2L);
        staff.setName("Dr. Rao");
        staff.setRole(Role.STAFF);

        offering = new ServiceOffering();
        offering.setId(3L);
        offering.setName("Consultation");
        offering.setDurationMinutes(30);
        offering.setPrice(new BigDecimal("500.00"));
        offering.setActive(true);

        start = Instant.now().plus(Duration.ofDays(1));

        when(userRepository.findByEmail("asha@example.com")).thenReturn(Optional.of(customer));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(staff));
        when(serviceRepository.findById(3L)).thenReturn(Optional.of(offering));
    }

    @Test
    void booksAnAvailableSlot() {
        when(slotService.isBookableSlot(staff, offering, start)).thenReturn(true);
        when(appointmentRepository.existsOverlap(eq(2L), eq(AppointmentStatus.BOOKED), any(), any()))
            .thenReturn(false);
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(i -> i.getArgument(0));

        AppointmentResponse response = service.book("asha@example.com", new BookRequest(2L, 3L, start));

        assertEquals("BOOKED", response.status());
        assertEquals(start.plus(Duration.ofMinutes(30)), response.endTime());
        assertEquals("Dr. Rao", response.staffName());
    }

    @Test
    void rejectsOverlappingBookingWithConflict() {
        when(slotService.isBookableSlot(staff, offering, start)).thenReturn(true);
        when(appointmentRepository.existsOverlap(eq(2L), eq(AppointmentStatus.BOOKED), any(), any()))
            .thenReturn(true);

        assertThrows(ConflictException.class,
            () -> service.book("asha@example.com", new BookRequest(2L, 3L, start)));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsTimeThatIsNotAnAvailableSlot() {
        when(slotService.isBookableSlot(staff, offering, start)).thenReturn(false);

        assertThrows(BadRequestException.class,
            () -> service.book("asha@example.com", new BookRequest(2L, 3L, start)));
        verify(appointmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsPastAppointments() {
        Instant past = Instant.now().minus(Duration.ofHours(1));

        assertThrows(BadRequestException.class,
            () -> service.book("asha@example.com", new BookRequest(2L, 3L, past)));
    }
}
