
package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.repository.PaymentIdempotencyRepository;
import com.payflow.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentIdempotencyRepository idempotencyRepository;
    private final PaymentRequestHasher requestHasher;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentIdempotencyRepository idempotencyRepository,
            PaymentRequestHasher requestHasher
    ) {
        this.paymentRepository = paymentRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.requestHasher = requestHasher;
    }

    @Transactional
    public Payment createPayment(
            Long userId,
            PaymentRequest request,
            String idempotencyKey
    ) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user id");
        }

        if (request == null) {
            throw new IllegalArgumentException("Payment request is required");
        }

        BigDecimal amount = request.amount();
        String currency = request.currency();

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero");
        }

        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("Invalid currency");
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {
            throw new IllegalArgumentException("Invalid idempotency key");
        }

        String requestHash = requestHasher.hash(request);
        String paymentReference = "PAY-" + UUID.randomUUID();

        int inserted = idempotencyRepository.insertIfAbsent(
                userId,
                idempotencyKey,
                requestHash,
                paymentReference
        );

        if (inserted == 0) {
            var existingRecord = idempotencyRepository
                    .findByUserIdAndIdempotencyKey(userId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException(
                            "Idempotency record not found after conflict"
                    ));

            if (!existingRecord.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key already used with different request"
                );
            }

            return paymentRepository
                    .findByPaymentReference(existingRecord.getPaymentReference())
                    .orElseThrow(() -> new IllegalStateException(
                            "Payment not found for existing idempotency record"
                    ));
        }

        Payment payment = new Payment();

        payment.setPaymentReference(paymentReference);
        payment.setUserId(userId);
        payment.setAmount(amount);
        payment.setCurrency(currency);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setDescription(request.description());

        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment updatePaymentStatus(
            String paymentReference,
            PaymentStatus nextStatus
    ) {
        Payment payment = paymentRepository
                .findWithOptimisticLockByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        payment.transitionTo(nextStatus);

        return paymentRepository.save(payment);
    }

    @Transactional(readOnly = true)
    public Payment getPaymentByReference(String paymentReference, Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user id");
        }

        Payment payment = paymentRepository.findByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        if (!payment.getUserId().equals(userId)) {
            throw new PaymentNotFoundException("Payment not found");
        }
        return payment;

    }

    @Transactional(readOnly = true)
    public List<Payment> getUserPayments(Long userId) {
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}