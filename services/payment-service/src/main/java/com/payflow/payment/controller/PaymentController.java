package com.payflow.payment.controller;

import com.payflow.payment.client.RazorpayClient;
import com.payflow.payment.client.RazorpaySignatureVerifier;
import com.payflow.payment.config.RazorpayProperties;
import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.dto.PaymentResponse;
import com.payflow.payment.dto.RazorpayPaymentVerificationRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.security.AuthenticatedUser;
import com.payflow.payment.service.PaymentOrchestrator;
import com.payflow.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentOrchestrator paymentOrchestrator;
    private final RazorpayProperties razorpayProperties;
    private final RazorpayClient razorpayClient;
    private final RazorpaySignatureVerifier razorpaySignatureVerifier;

    public PaymentController(
            PaymentService paymentService,
            PaymentOrchestrator paymentOrchestrator,
            RazorpayProperties razorpayProperties,
            RazorpayClient razorpayClient,
            RazorpaySignatureVerifier razorpaySignatureVerifier
    ) {
        this.paymentService = paymentService;
        this.paymentOrchestrator = paymentOrchestrator;
        this.razorpayProperties = razorpayProperties;
        this.razorpayClient = razorpayClient;
        this.razorpaySignatureVerifier = razorpaySignatureVerifier;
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

        PaymentResponse response = payment.getPaymentMethod() == PaymentMethod.UPI
                ? PaymentResponse.from(payment, razorpayProperties.keyId())
                : PaymentResponse.from(payment);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(response);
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


    @PostMapping("/{paymentReference}/verify")
    public ResponseEntity<PaymentResponse> verifyRazorpayPayment(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @PathVariable String paymentReference,
            @Valid @RequestBody RazorpayPaymentVerificationRequest request
    ) {
        Long userId = authenticatedUser.userId();

        // 1. Verify payment ownership.
        Payment payment = paymentService.getPaymentByReference(
                paymentReference,
                userId
        );

        if (payment.getPaymentMethod() != PaymentMethod.UPI) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Razorpay verification is only supported for UPI payments"
            );
        }

        // 2. Verify that the supplied order belongs to this payment.
        if (!request.razorpayOrderId().equals(payment.getProviderReference())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Razorpay order does not match this payment"
            );
        }

        // 3. Verify Razorpay checkout signature.
        boolean validSignature = razorpaySignatureVerifier.verifySignature(
                request.razorpayOrderId(),
                request.razorpayPaymentId(),
                request.razorpaySignature()
        );

        if (!validSignature) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Razorpay payment signature"
            );
        }

        // 4. Fetch actual payment details from Razorpay.
        RazorpayClient.RazorpayPaymentResponse providerPayment =
                razorpayClient.fetchPayment(request.razorpayPaymentId());

        // 5. Verify provider response against our payment.
        if (!request.razorpayPaymentId().equals(providerPayment.id())
                || !request.razorpayOrderId().equals(providerPayment.orderId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Razorpay payment details do not match"
            );
        }

        long expectedAmount = payment.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (providerPayment.amount() == null
                || providerPayment.amount() != expectedAmount
                || !payment.getCurrency().equals(providerPayment.currency())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Razorpay payment amount or currency mismatch"
            );
        }

        // 6. Persist verified Razorpay Payment ID.
        Payment updatedPayment = paymentService.saveProviderPaymentId(
                paymentReference,
                request.razorpayOrderId(),
                request.razorpayPaymentId()
        );

        // 7. Mark SUCCESS only after Razorpay confirms capture.
        if ("captured".equalsIgnoreCase(providerPayment.status())) {
            updatedPayment = paymentService.updatePaymentStatus(
                    paymentReference,
                    com.payflow.payment.entity.PaymentStatus.SUCCESS
            );

            return ResponseEntity.ok(
                    PaymentResponse.from(
                            updatedPayment,
                            razorpayProperties.keyId()
                    )
            );
        }

        // Payment is verified but not captured yet.
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(
                        PaymentResponse.from(
                                updatedPayment,
                                razorpayProperties.keyId()
                        )
                );
    }

}