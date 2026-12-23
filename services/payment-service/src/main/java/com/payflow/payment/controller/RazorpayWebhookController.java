package com.payflow.payment.controller;

import com.payflow.payment.client.RazorpayWebhookSignatureVerifier;
import com.payflow.payment.service.RazorpayWebhookService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments/webhook")
public class RazorpayWebhookController {

    private final RazorpayWebhookSignatureVerifier signatureVerifier;
    private final RazorpayWebhookService webhookService;

    public RazorpayWebhookController(
            RazorpayWebhookSignatureVerifier signatureVerifier,
            RazorpayWebhookService webhookService
    ) {
        this.signatureVerifier = signatureVerifier;
        this.webhookService = webhookService;
    }

    @PostMapping("/razorpay")
    public ResponseEntity<Void> handleRazorpayWebhook(
            @RequestBody String rawBody,
            @RequestHeader("X-Razorpay-Signature") String signature,
            @RequestHeader("x-razorpay-event-id") String eventId
    ) {

        boolean validSignature =
                signatureVerifier.verifySignature(rawBody, signature);

        if (!validSignature) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        webhookService.processWebhook(eventId, rawBody);

        return ResponseEntity.ok().build();
    }
}