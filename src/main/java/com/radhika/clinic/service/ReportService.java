package com.radhika.clinic.service;

import com.radhika.clinic.config.ClinicProperties;
import com.radhika.clinic.domain.InvoiceStatus;
import com.radhika.clinic.dto.Dtos.DailyReport;
import com.radhika.clinic.repository.InvoiceRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final InvoiceRepository invoiceRepository;
    private final ClinicProperties properties;

    public ReportService(InvoiceRepository invoiceRepository, ClinicProperties properties) {
        this.invoiceRepository = invoiceRepository;
        this.properties = properties;
    }

    /** Revenue from invoices paid during the given clinic-local day. */
    @Transactional(readOnly = true)
    public DailyReport daily(LocalDate date) {
        ZoneId zone = ZoneId.of(properties.timezone());
        Instant from = date.atStartOfDay(zone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();
        return new DailyReport(date,
            invoiceRepository.countPaidBetween(InvoiceStatus.PAID, from, to),
            invoiceRepository.sumTotalPaidBetween(InvoiceStatus.PAID, from, to));
    }
}
