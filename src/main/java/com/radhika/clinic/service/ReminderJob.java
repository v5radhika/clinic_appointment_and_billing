package com.radhika.clinic.service;

import com.radhika.clinic.domain.Appointment;
import com.radhika.clinic.domain.AppointmentStatus;
import com.radhika.clinic.repository.AppointmentRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds appointments starting within 24 hours that have not been reminded yet.
 * It currently logs the reminder; plug an email or SMS sender in at the marked line.
 * With several app instances, add ShedLock so only one instance runs the job.
 */
@Component
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);

    private final AppointmentRepository appointmentRepository;

    public ReminderJob(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Scheduled(fixedDelayString = "PT15M")
    @Transactional
    public void sendReminders() {
        Instant now = Instant.now();
        List<Appointment> due = appointmentRepository.findDueForReminder(
            AppointmentStatus.BOOKED, now, now.plus(Duration.ofHours(24)));
        for (Appointment a : due) {
            // TODO: send email or SMS to a.getCustomer().getEmail() here.
            log.info("Reminder: {} has {} with {} at {}", a.getCustomer().getEmail(),
                a.getService().getName(), a.getStaff().getName(), a.getStartTime());
            a.setReminderSent(true);
        }
    }
}
