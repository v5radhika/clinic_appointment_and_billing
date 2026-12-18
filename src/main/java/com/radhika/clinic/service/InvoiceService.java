package com.radhika.clinic.service;

import com.radhika.clinic.config.ClinicProperties;
import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.Invoice;
import com.radhika.clinic.domain.InvoiceStatus;
import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.dto.Dtos.InvoiceResponse;
import com.radhika.clinic.exception.BadRequestException;
import com.radhika.clinic.exception.NotFoundException;
import com.radhika.clinic.repository.InvoiceRepository;
import com.radhika.clinic.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final UserRepository userRepository;
    private final ClinicProperties properties;

    public InvoiceService(InvoiceRepository invoiceRepository, UserRepository userRepository,
                          ClinicProperties properties) {
        this.invoiceRepository = invoiceRepository;
        this.userRepository = userRepository;
        this.properties = properties;
    }

    /** Called when an appointment is completed. Money is always BigDecimal, rounded HALF_UP to 2 places. */
    @Transactional
    public Invoice issueFor(Appointment appointment) {
        BigDecimal amount = appointment.getService().getPrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = amount.multiply(properties.taxRate()).setScale(2, RoundingMode.HALF_UP);
        Invoice invoice = new Invoice();
        invoice.setAppointment(appointment);
        invoice.setAmount(amount);
        invoice.setTax(tax);
        invoice.setTotal(amount.add(tax));
        return invoiceRepository.save(invoice);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getForAppointment(Long appointmentId, String callerEmail) {
        Invoice invoice = invoiceRepository.findByAppointmentId(appointmentId)
            .orElseThrow(() -> new NotFoundException("Invoice not found"));
        User caller = userRepository.findByEmail(callerEmail).orElseThrow();
        Appointment a = invoice.getAppointment();
        boolean allowed = caller.getRole() == Role.ADMIN
            || a.getCustomer().getId().equals(caller.getId())
            || a.getStaff().getId().equals(caller.getId());
        if (!allowed) {
            throw new AccessDeniedException("Not allowed to view this invoice");
        }
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse markPaid(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
            .orElseThrow(() -> new NotFoundException("Invoice not found"));
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new BadRequestException("Invoice is already paid");
        }
        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(Instant.now());
        return toResponse(invoice);
    }

    static InvoiceResponse toResponse(Invoice i) {
        return new InvoiceResponse(i.getId(), i.getAppointment().getId(), i.getAmount(), i.getTax(),
            i.getTotal(), i.getStatus().name(), i.getIssuedAt(), i.getPaidAt());
    }
}
