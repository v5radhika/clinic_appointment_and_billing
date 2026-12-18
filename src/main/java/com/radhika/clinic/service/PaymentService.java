package com.radhika.clinic.service;

import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.Invoice;
import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.dto.Dtos.PaymentIntentResponse;
import com.radhika.clinic.exception.NotFoundException;
import com.radhika.clinic.repository.AppointmentRepository;
import com.radhika.clinic.repository.InvoiceRepository;
import com.radhika.clinic.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Payment intent stub. In production, integrate with Stripe/Razorpay here:
 * create a PaymentIntent on the provider, store the provider's intent id,
 * and return the clientSecret to the frontend for confirmation.
 */
@Service
public class PaymentService {

    private final AppointmentRepository appointmentRepository;
    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;

    public PaymentService(AppointmentRepository appointmentRepository,
                          InvoiceRepository invoiceRepository, UserRepository userRepository) {
        this.appointmentRepository = appointmentRepository;
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PaymentIntentResponse createIntent(String callerEmail, Long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId)
            .orElseThrow(() -> new NotFoundException("Appointment not found"));
        User caller = userRepository.findByEmail(callerEmail).orElseThrow();
        boolean allowed = caller.getRole() == Role.ADMIN
            || appointment.getCustomer().getId().equals(caller.getId())
            || appointment.getStaff().getId().equals(caller.getId());
        if (!allowed) {
            throw new AccessDeniedException("Not allowed to pay for this appointment");
        }
        Invoice invoice = invoiceRepository.findByAppointmentId(appointmentId)
            .orElseThrow(() -> new NotFoundException("Invoice not found"));

        // TODO: replace with actual Stripe/Razorpay PaymentIntent creation
        String intentId = "pi_" + UUID.randomUUID();
        String clientSecret = intentId + "_secret_" + UUID.randomUUID();

        return new PaymentIntentResponse(intentId, clientSecret, invoice.getTotal(),
            "requires_payment_method");
    }
}
