package com.radhika.clinic.web;

import com.radhika.clinic.dto.Dtos.AppointmentResponse;
import com.radhika.clinic.dto.Dtos.BookRequest;
import com.radhika.clinic.dto.Dtos.SlotResponse;
import com.radhika.clinic.service.AppointmentService;
import com.radhika.clinic.service.SlotService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AppointmentController {

    private final AppointmentService appointmentService;
    private final SlotService slotService;

    public AppointmentController(AppointmentService appointmentService, SlotService slotService) {
        this.appointmentService = appointmentService;
        this.slotService = slotService;
    }

    @GetMapping("/slots")
    public List<SlotResponse> slots(@RequestParam Long staffId, @RequestParam Long serviceId,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return slotService.availableSlots(staffId, serviceId, date);
    }

    @PostMapping("/appointments")
    @PreAuthorize("hasRole('CUSTOMER')")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(Principal principal, @Valid @RequestBody BookRequest request) {
        return appointmentService.book(principal.getName(), request);
    }

    @GetMapping("/appointments/my")
    public Page<AppointmentResponse> mine(Principal principal,
                                          @PageableDefault(size = 20, sort = "startTime,desc") Pageable pageable) {
        return appointmentService.myAppointments(principal.getName(), pageable);
    }

    @PatchMapping("/appointments/{id}/cancel")
    public AppointmentResponse cancel(@PathVariable Long id, Principal principal) {
        return appointmentService.cancel(id, principal.getName());
    }

    @PatchMapping("/appointments/{id}/complete")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public AppointmentResponse complete(@PathVariable Long id, Principal principal) {
        return appointmentService.complete(id, principal.getName());
    }
}
