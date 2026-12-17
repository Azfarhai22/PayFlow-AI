
package com.payflow.payment.controller;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.dto.PaymentResponse;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.service.PaymentOrchestrator;
import com.payflow.payment.service.PaymentService;
import com.payflow.payment.security.AuthenticatedUser;
import jakarta.validation.Valid;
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

    public PaymentController(
            PaymentService paymentService,
            PaymentOrchestrator paymentOrchestrator
    ) {
        this.paymentService = paymentService;
        this.paymentOrchestrator = paymentOrchestrator;
    }

    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Valid @RequestBody PaymentRequest request,
            @RequestHeader("Idempotency-Key") String idempotency
    ) {
        Long userId = authenticatedUser.userId();
        Payment payment = paymentOrchestrator.initiatePayment(
                userId,
                request,
                idempotency
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PaymentResponse.from(payment));
    }

    @GetMapping("/{paymentReference}")
    public ResponseEntity<PaymentResponse> getPayment(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable String paymentReference
    ) {
        Long userId = authenticatedUser.userId();
        return ResponseEntity.ok(
                PaymentResponse.from(
                        paymentService.getPaymentByReference(
                                paymentReference,
                                userId
                        )
                )
        );
    }

    @GetMapping("/user")
    public ResponseEntity<List<PaymentResponse>> getUserPayments(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser
    ) {
        Long userId = authenticatedUser.userId();
        List<PaymentResponse> payments = paymentService.getUserPayments(userId)
                .stream()
                .map(PaymentResponse::from)
                .toList();

        return ResponseEntity.ok(payments);
    }
}