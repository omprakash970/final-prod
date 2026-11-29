package com.cravedash.paymentservice.controller;

import com.cravedash.paymentservice.dto.CreatePaymentRequest;
import com.cravedash.paymentservice.dto.PaymentResponse;
import com.cravedash.paymentservice.entity.PaymentStatus;
import com.cravedash.paymentservice.security.CurrentUser;
import com.cravedash.paymentservice.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody CreatePaymentRequest request,
            CurrentUser user) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(paymentService.createPayment(request, user));
    }

    @GetMapping
    public ResponseEntity<List<PaymentResponse>> getAllPayments(CurrentUser user) {

        return ResponseEntity.ok(paymentService.getAllPayments(user));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPayment(
            @PathVariable Long id,
            CurrentUser user) {

        return ResponseEntity.ok(paymentService.getPayment(id, user));
    }

    @GetMapping("/order/{orderId}")
    public ResponseEntity<PaymentResponse> getPaymentByOrder(
            @PathVariable Long orderId,
            CurrentUser user) {

        return ResponseEntity.ok(paymentService.getPaymentByOrder(orderId, user));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<PaymentResponse> updateStatus(
            @PathVariable Long id,
            @RequestParam PaymentStatus status,
            CurrentUser user) {

        return ResponseEntity.ok(paymentService.updateStatus(id, status, user));
    }
}
