package com.radhika.clinic.web;

import com.radhika.clinic.dto.Dtos.CreateStaffRequest;
import com.radhika.clinic.dto.Dtos.SetWorkingHoursRequest;
import com.radhika.clinic.dto.Dtos.StaffResponse;
import com.radhika.clinic.service.StaffService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/staff")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping
    public Page<StaffResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return staffService.list(pageable);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffResponse create(@Valid @RequestBody CreateStaffRequest request) {
        return staffService.create(request);
    }

    @PutMapping("/{staffId}/working-hours")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setWorkingHours(@PathVariable Long staffId, @Valid @RequestBody SetWorkingHoursRequest request) {
        staffService.setWorkingHours(staffId, request);
    }
}
