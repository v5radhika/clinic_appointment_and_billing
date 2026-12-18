package com.radhika.clinic.repository;

import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.AppointmentStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
        select count(a) > 0 from Appointment a
        where a.staff.id = :staffId and a.status = :status
          and a.startTime < :end and a.endTime > :start
        """)
    boolean existsOverlap(@Param("staffId") Long staffId, @Param("status") AppointmentStatus status,
                          @Param("start") Instant start, @Param("end") Instant end);

    @Query("""
        select a from Appointment a
        where a.staff.id = :staffId and a.status = :status
          and a.startTime < :to and a.endTime > :from
        """)
    List<Appointment> findInRange(@Param("staffId") Long staffId, @Param("status") AppointmentStatus status,
                                  @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
        select a from Appointment a
        join fetch a.customer join fetch a.staff join fetch a.service
        where a.customer.id = :customerId order by a.startTime desc
        """)
    Page<Appointment> findByCustomer(@Param("customerId") Long customerId, Pageable pageable);

    @Query("""
        select a from Appointment a
        join fetch a.customer join fetch a.staff join fetch a.service
        where a.status = :status and a.reminderSent = false
          and a.startTime between :from and :to
        """)
    List<Appointment> findDueForReminder(@Param("status") AppointmentStatus status,
                                         @Param("from") Instant from, @Param("to") Instant to);
}
