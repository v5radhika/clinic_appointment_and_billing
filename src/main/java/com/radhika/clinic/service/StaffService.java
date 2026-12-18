package com.radhika.clinic.service;

import com.radhika.clinic.domain.Role;
import com.radhika.clinic.domain.User;
import com.radhika.clinic.domain.WorkingHours;
import com.radhika.clinic.dto.Dtos.CreateStaffRequest;
import com.radhika.clinic.dto.Dtos.SetWorkingHoursRequest;
import com.radhika.clinic.dto.Dtos.StaffResponse;
import com.radhika.clinic.dto.Dtos.WorkingHoursRequest;
import com.radhika.clinic.exception.BadRequestException;
import com.radhika.clinic.exception.ConflictException;
import com.radhika.clinic.exception.NotFoundException;
import com.radhika.clinic.repository.UserRepository;
import com.radhika.clinic.repository.WorkingHoursRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffService {

    private final UserRepository userRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final PasswordEncoder passwordEncoder;

    public StaffService(UserRepository userRepository, WorkingHoursRepository workingHoursRepository,
                        PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public StaffResponse create(CreateStaffRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }
        User staff = new User();
        staff.setName(request.name().trim());
        staff.setEmail(email);
        staff.setPassword(passwordEncoder.encode(request.password()));
        staff.setRole(Role.STAFF);
        return toResponse(userRepository.save(staff));
    }

    @Transactional(readOnly = true)
    public Page<StaffResponse> list(Pageable pageable) {
        return userRepository.findByRole(Role.STAFF, pageable).map(StaffService::toResponse);
    }

    /** Replaces the staff member's whole weekly schedule. */
    @Transactional
    public void setWorkingHours(Long staffId, SetWorkingHoursRequest request) {
        User staff = userRepository.findById(staffId)
            .filter(u -> u.getRole() == Role.STAFF)
            .orElseThrow(() -> new NotFoundException("Staff member not found"));
        for (WorkingHoursRequest h : request.hours()) {
            if (!h.startTime().isBefore(h.endTime())) {
                throw new BadRequestException("startTime must be before endTime");
            }
        }
        workingHoursRepository.deleteByStaffId(staffId);
        workingHoursRepository.flush();
        List<WorkingHours> rows = request.hours().stream().map(h -> {
            WorkingHours w = new WorkingHours();
            w.setStaff(staff);
            w.setDayOfWeek(h.dayOfWeek());
            w.setStartTime(h.startTime());
            w.setEndTime(h.endTime());
            return w;
        }).toList();
        workingHoursRepository.saveAll(rows);
    }

    private static StaffResponse toResponse(User u) {
        return new StaffResponse(u.getId(), u.getName(), u.getEmail());
    }
}
