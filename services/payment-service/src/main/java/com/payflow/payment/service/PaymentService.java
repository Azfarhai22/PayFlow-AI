package com.payflow.payment.service;

import com.payflow.payment.dto.PaymentRequest;
import com.payflow.payment.entity.Payment;
import com.payflow.payment.entity.PaymentMethod;
import com.payflow.payment.entity.PaymentStatus;
import com.payflow.payment.exception.IdempotencyConflictException;
import com.payflow.payment.exception.PaymentNotFoundException;
import com.payflow.payment.repository.PaymentIdempotencyRepository;
import com.payflow.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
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
        PaymentMethod paymentMethod = request.paymentMethod() == null
                ? PaymentMethod.WALLET
                : request.paymentMethod();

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

            boolean matchesCurrentRequest = existingRecord.getRequestHash().equals(requestHash);
            boolean matchesLegacyWalletRequest = paymentMethod == PaymentMethod.WALLET
                    && existingRecord.getRequestHash().equals(requestHasher.hashLegacy(request));

            if (!matchesCurrentRequest && !matchesLegacyWalletRequest) {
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
        payment.setPaymentMethod(paymentMethod);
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

    @Transactional
    public Payment saveProviderReference(
            String paymentReference,
            String providerReference
    ) {
        if (providerReference == null || providerReference.isBlank()
                || providerReference.length() > 150) {
            throw new IllegalArgumentException("Invalid provider reference");
        }

        Payment payment = paymentRepository
                .findWithOptimisticLockByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        if (payment.getStatus() != PaymentStatus.PROCESSING) {
            throw new IllegalStateException(
                    "Provider reference can only be saved for a processing payment"
            );
        }

        String existingReference = payment.getProviderReference();
        if (existingReference != null && !existingReference.equals(providerReference)) {
            throw new IllegalStateException(
                    "Provider reference cannot be changed once assigned"
            );
        }

        payment.setProviderReference(providerReference);
        return paymentRepository.save(payment);
    }


    @Transactional
    public Payment saveProviderPaymentId(
            String paymentReference,
            String providerOrderId,
            String providerPaymentId
    ) {
        if (providerOrderId == null || providerOrderId.isBlank()
                || providerOrderId.length() > 150) {
            throw new IllegalArgumentException("Invalid provider order id");
        }

        if (providerPaymentId == null || providerPaymentId.isBlank()
                || providerPaymentId.length() > 150) {
            throw new IllegalArgumentException("Invalid provider payment id");
        }

        Payment payment = paymentRepository
                .findWithOptimisticLockByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        boolean eligibleStatus = payment.getStatus() == PaymentStatus.PROCESSING
                || (payment.getStatus() == PaymentStatus.REQUIRES_RECONCILIATION
                && payment.getPaymentMethod() == PaymentMethod.UPI);
        if (!eligibleStatus || payment.getPaymentMethod() != PaymentMethod.UPI) {
            throw new IllegalStateException(
                    "Provider payment id can only be saved for a processing or reconciling UPI payment"
            );
        }

        if (!providerOrderId.equals(payment.getProviderReference())) {
            throw new IllegalStateException(
                    "Provider order id does not match the payment"
            );
        }

        String existingPaymentId = payment.getProviderPaymentId();

        if (existingPaymentId != null && !existingPaymentId.equals(providerPaymentId)) {
            throw new IllegalStateException(
                    "Provider payment id cannot be changed once assigned"
            );
        }

        payment.setProviderPaymentId(providerPaymentId);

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
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("Invalid user id");
        }

        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<String> findRecoveryCandidates() {
        return paymentRepository.findRecoveryCandidates(
                LocalDateTime.now()
        );
    }

    @Transactional
    public boolean claimPaymentForRecovery(
            String paymentReference,
            String workerId
    ) {
        LocalDateTime now = LocalDateTime.now();

        int claimed = paymentRepository.claimForRecovery(
                paymentReference,
                workerId,
                now,
                now.plusSeconds(30)
        );

        return claimed == 1;
    }

    @Transactional(readOnly = true)
    public Payment getClaimedPaymentForRecovery(
            String paymentReference,
            String workerId
    ) {
        Payment payment = paymentRepository
                .findByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        verifyRecoveryLease(payment, workerId);

        return payment;
    }

    @Transactional
    public void completeRecovery(
            String paymentReference,
            String workerId,
            PaymentStatus nextStatus
    ) {
        Payment payment = paymentRepository
                .findWithOptimisticLockByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        verifyRecoveryLease(payment, workerId);

        payment.transitionTo(nextStatus);
        paymentRepository.save(payment);
    }

    @Transactional
    public void rescheduleRecovery(
            String paymentReference,
            String workerId,
            String errorMessage
    ) {
        Payment payment = paymentRepository
                .findWithOptimisticLockByPaymentReference(paymentReference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found"));

        verifyRecoveryLease(payment, workerId);

        int attempts = payment.getRecoveryAttempts() + 1;
        payment.setRecoveryAttempts(attempts);

        payment.setLastRecoveryError(
                errorMessage == null
                        ? "Unknown recovery error"
                        : errorMessage.substring(
                        0,
                        Math.min(errorMessage.length(), 500)
                )
        );

        if (attempts >= 2 && payment.getPaymentMethod() != PaymentMethod.UPI) {
            payment.transitionTo(PaymentStatus.REQUIRES_RECONCILIATION);
            paymentRepository.save(payment);
            return;
        }

        if (attempts >= 2 && payment.getStatus() == PaymentStatus.PROCESSING) {
            payment.transitionTo(PaymentStatus.REQUIRES_RECONCILIATION);
        }

        long delaySeconds = Math.min(
                300,
                30L * (1L << Math.min(attempts, 4))
        );

        payment.setNextRecoveryAt(
                LocalDateTime.now().plusSeconds(delaySeconds)
        );

        payment.setRecoveryLeaseOwner(null);
        payment.setRecoveryLeaseUntil(null);

        paymentRepository.save(payment);
    }

    private void verifyRecoveryLease(Payment payment, String workerId) {
        boolean recoverableStatus = payment.getStatus() == PaymentStatus.PROCESSING
                || (payment.getStatus() == PaymentStatus.REQUIRES_RECONCILIATION
                && payment.getPaymentMethod() == PaymentMethod.UPI);
        if (!recoverableStatus
                || !workerId.equals(payment.getRecoveryLeaseOwner())
                || payment.getRecoveryLeaseUntil() == null
                || !payment.getRecoveryLeaseUntil().isAfter(LocalDateTime.now())) {

            throw new IllegalStateException(
                    "Recovery lease is no longer valid for this worker"
            );
        }
    }
}