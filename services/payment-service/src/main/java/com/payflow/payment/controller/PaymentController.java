package com.payflow.payment.controller;

import com.payflow.payment.entity.Payment;
import com.payflow.payment.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<Payment> createPayment(
            @RequestParam Long userId,
            @RequestParam BigDecimal amount,
            @RequestParam String currency,
            @RequestParam(required = false) String description) {

        Payment payment = paymentService.createPayment(
                userId, amount, currency, description
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(payment);
    }

    @GetMapping("/{paymentReference}")
    public ResponseEntity<Payment> getPayment(
            @PathVariable String paymentReference){

        return ResponseEntity.ok(
                paymentService.getPaymentByReference(
                        paymentReference)
        );
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Payment>> getUserPayments(
            @PathVariable Long userId){

        return ResponseEntity.ok(
                paymentService.getUserPayments(userId));
    }
}











