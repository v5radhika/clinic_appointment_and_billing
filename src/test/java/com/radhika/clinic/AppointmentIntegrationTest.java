package com.radhika.clinic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.radhika.clinic.dto.Dtos.AppointmentResponse;
import com.radhika.clinic.dto.Dtos.AuthResponse;
import com.radhika.clinic.dto.Dtos.BookRequest;
import com.radhika.clinic.dto.Dtos.CreateStaffRequest;
import com.radhika.clinic.dto.Dtos.RegisterRequest;
import com.radhika.clinic.dto.Dtos.ServiceRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriComponentsBuilder;

@DisabledOnOs(OS.WINDOWS)
class AppointmentIntegrationTest extends AbstractIntegrationTest {

    private final TestRestTemplate rest = new TestRestTemplate();

    private String adminToken() {
        ResponseEntity<AuthResponse> res = rest.postForEntity(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/auth/login").build().toUri(),
            new RegisterRequest("Admin", "admin@clinic.local", "Admin@12345"), AuthResponse.class);
        return res.getBody().token();
    }

    private String customerToken() {
        ResponseEntity<AuthResponse> res = rest.postForEntity(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/auth/register").build().toUri(),
            new RegisterRequest("Asha", "asha@example.com", "Customer@123"), AuthResponse.class);
        return res.getBody().token();
    }

    private HttpHeaders auth(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    @Test
    void fullFlowAdminCreatesServiceStaffBooksAppointment() {
        String admin = adminToken();

        // Create service
        ResponseEntity<Void> svc = rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/services").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new ServiceRequest("Consultation", 30, new BigDecimal("500.00")), auth(admin)),
            Void.class);
        assertEquals(201, svc.getStatusCode().value());

        // Create staff
        ResponseEntity<Void> staff = rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/staff").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new CreateStaffRequest("Dr. Rao", "rao@clinic.local", "Doctor@123"), auth(admin)),
            Void.class);
        assertEquals(201, staff.getStatusCode().value());

        String customer = customerToken();

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);

        // Book appointment
        ResponseEntity<AppointmentResponse> booked = rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/appointments").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new BookRequest(2L, 1L, start), auth(customer)),
            AppointmentResponse.class);
        assertEquals(201, booked.getStatusCode().value());
        assertNotNull(booked.getBody());
        assertEquals("BOOKED", booked.getBody().status());
    }

    @Test
    void concurrentDoubleBookingIsRejected() throws Exception {
        String admin = adminToken();

        // Create service
        rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/services").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new ServiceRequest("Consultation", 30, new BigDecimal("500.00")), auth(admin)),
            Void.class);

        // Create staff
        rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/staff").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new CreateStaffRequest("Dr. Rao", "rao@clinic.local", "Doctor@123"), auth(admin)),
            Void.class);

        String customer1 = customerToken();
        String customer2 = customerToken();

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);

        // Register customers already done via customerToken() which registers
        // Now both try to book the same slot concurrently
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Callable<ResponseEntity<AppointmentResponse>>> tasks = new ArrayList<>();
        tasks.add(() -> rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/appointments").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new BookRequest(2L, 1L, start), auth(customer1)),
            AppointmentResponse.class));
        tasks.add(() -> rest.exchange(
            UriComponentsBuilder.fromHttpUrl("http://localhost:" + port)
                .path("/api/v1/appointments").build().toUri(),
            HttpMethod.POST,
            new HttpEntity<>(new BookRequest(2L, 1L, start), auth(customer2)),
            AppointmentResponse.class));

        List<Future<ResponseEntity<AppointmentResponse>>> results = executor.invokeAll(tasks);
        executor.shutdown();

        int successCount = 0;
        int conflictCount = 0;
        for (Future<ResponseEntity<AppointmentResponse>> f : results) {
            ResponseEntity<AppointmentResponse> res = f.get();
            if (res.getStatusCode().is2xxSuccessful()) successCount++;
            if (res.getStatusCode().is4xxClientError()) conflictCount++;
        }

        // Exactly one should succeed, the other should be rejected (409 Conflict)
        assertEquals(1, successCount, "Exactly one booking should succeed");
        assertEquals(1, conflictCount, "Exactly one booking should be rejected with conflict");
        assertTrue(successCount + conflictCount == 2);
    }
}
