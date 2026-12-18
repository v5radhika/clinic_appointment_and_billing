package com.radhika.clinic.repository;

import com.radhika.clinic.domain.Invoice;
import com.radhika.clinic.domain.InvoiceStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByAppointmentId(Long appointmentId);

    @Query("""
        select coalesce(sum(i.total), 0) from Invoice i
        where i.status = :status and i.paidAt >= :from and i.paidAt < :to
        """)
    BigDecimal sumTotalPaidBetween(@Param("status") InvoiceStatus status,
                                   @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
        select count(i) from Invoice i
        where i.status = :status and i.paidAt >= :from and i.paidAt < :to
        """)
    long countPaidBetween(@Param("status") InvoiceStatus status,
                          @Param("from") Instant from, @Param("to") Instant to);
}
