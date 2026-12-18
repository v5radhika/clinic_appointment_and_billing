package com.radhika.clinic.web;

import com.radhika.clinic.dto.Dtos.DailyReport;
import com.radhika.clinic.dto.Dtos.InvoiceResponse;
import com.radhika.clinic.service.InvoiceService;
import com.radhika.clinic.service.ReportService;
import java.security.Principal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class BillingController {

    private final InvoiceService invoiceService;
    private final ReportService reportService;

    public BillingController(InvoiceService invoiceService, ReportService reportService) {
        this.invoiceService = invoiceService;
        this.reportService = reportService;
    }

    @GetMapping("/appointments/{appointmentId}/invoice")
    public InvoiceResponse invoice(@PathVariable Long appointmentId, Principal principal) {
        return invoiceService.getForAppointment(appointmentId, principal.getName());
    }

    @PatchMapping("/invoices/{id}/pay")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public InvoiceResponse pay(@PathVariable Long id) {
        return invoiceService.markPaid(id);
    }

    @GetMapping("/reports/daily")
    @PreAuthorize("hasRole('ADMIN')")
    public DailyReport daily(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.daily(date);
    }
}
