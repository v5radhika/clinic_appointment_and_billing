package com.radhika.clinic.repository;

import com.radhika.clinic.domain.WorkingHours;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {
    List<WorkingHours> findByStaffIdAndDayOfWeek(Long staffId, int dayOfWeek);

    void deleteByStaffId(Long staffId);
}
