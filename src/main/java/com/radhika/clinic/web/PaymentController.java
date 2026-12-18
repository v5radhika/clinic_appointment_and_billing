package com.radhika.clinic.web;

import com.radhika.clinic.dto.Dtos.PaymentIntentRequest;
import com.radhika.clinic.dto.Dtos.PaymentIntentResponse;
import com.radhika.clinic.service.PaymentService;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/intent")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentIntentResponse createIntent(Principal principal,
                                              @RequestBody PaymentIntentRequest request) {
        return paymentService.createIntent(principal.getName(), request.appointmentId());
    }
}
