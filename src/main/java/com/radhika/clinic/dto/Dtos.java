package com.radhika.clinic.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Request and response payloads, grouped in one place to keep the project easy to scan. */
public final class Dtos {
    private Dtos() { }

    // ----- auth -----
    public record RegisterRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password) { }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record AuthResponse(String token, String role) { }

    // ----- catalog and staff -----
    public record ServiceRequest(
        @NotBlank @Size(max = 100) String name,
        @Min(5) @Max(480) int durationMinutes,
        @NotNull @DecimalMin("0.00") BigDecimal price) { }

    public record ServiceResponse(Long id, String name, int durationMinutes, BigDecimal price) { }

    public record CreateStaffRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password) { }

    public record StaffResponse(Long id, String name, String email) { }

    public record WorkingHoursRequest(
        @Min(1) @Max(7) int dayOfWeek,
        @NotNull LocalTime startTime,
        @NotNull LocalTime endTime) { }

    public record SetWorkingHoursRequest(@NotEmpty List<@Valid WorkingHoursRequest> hours) { }

    // ----- scheduling -----
    public record SlotResponse(Instant start, Instant end) { }

    public record BookRequest(
        @NotNull Long staffId,
        @NotNull Long serviceId,
        @NotNull Instant startTime) { }

    public record AppointmentResponse(
        Long id, String customerName, String staffName, String serviceName,
        Instant startTime, Instant endTime, String status) { }

    // ----- billing and reports -----
    public record InvoiceResponse(
        Long id, Long appointmentId, BigDecimal amount, BigDecimal tax, BigDecimal total,
        String status, Instant issuedAt, Instant paidAt) { }

    public record DailyReport(LocalDate date, long paidInvoices, BigDecimal revenue) { }

    // ----- payments -----
    public record PaymentIntentRequest(Long appointmentId) { }

    public record PaymentIntentResponse(String paymentIntentId, String clientSecret,
                                        BigDecimal amount, String status) { }
}
