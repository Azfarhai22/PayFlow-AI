
package com.payflow.payment.controller;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.dto.PaymentResponse;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.service.PaymentOrchestrator;
import com.payflow.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentOrchestrator paymentOrchestrator;

    public PaymentController(PaymentService paymentService,  PaymentOrchestrator paymentOrchestrator) {
        this.paymentService = paymentService;
        this.paymentOrchestrator = paymentOrchestrator;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PaymentRequest request,
            @RequestHeader("Idempotency-Key") String idempotency,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorizationHeader){

        Payment payment = paymentOrchestrator.initiatePayment(
                userId,
                request,
                idempotency,
                authorizationHeader
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PaymentResponse.from(payment));
    }

    @GetMapping("/{paymentReference}")
    public ResponseEntity<PaymentResponse> getPayment(
            @AuthenticationPrincipal Long userId,
            @PathVariable String paymentReference) {

        return ResponseEntity.ok(
                PaymentResponse.from(
                        paymentService.getPaymentByReference(paymentReference, userId)
                )
        );
    }

    @GetMapping("/user")
    public ResponseEntity<List<PaymentResponse>> getUserPayments(
            @AuthenticationPrincipal Long userId) {

        List<PaymentResponse> payments = paymentService.getUserPayments(userId)
                .stream()
                .map(PaymentResponse::from)
                .toList();

        return ResponseEntity.ok(payments);
    }
}
