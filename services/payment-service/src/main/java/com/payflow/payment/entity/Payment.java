package com.payflow.payment.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "payments",
        indexes = {
                @Index(name = "idx_payment_user_id", columnList = "user_id"),
                @Index(name = "idx_payment_reference", columnList = "payment_reference")
        }
)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_reference", nullable = false, unique = true, length = 50)
    private String paymentReference;

    @Column(name = "provider_payment_id", length = 150)
    private String providerPaymentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    @ColumnDefault("'WALLET'")
    private PaymentMethod paymentMethod = PaymentMethod.WALLET;

    @Column(name = "provider_reference", length = 150)
    private String providerReference;

    @Version
    private Long version;

    @Column(length = 255)
    private String description;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "recovery_attempts", nullable = false)
    private Integer recoveryAttempts = 0;

    @Column(name = "next_recovery_at")
    private LocalDateTime nextRecoveryAt;

    @Column(name = "recovery_lease_owner", length = 100)
    private String recoveryLeaseOwner;

    @Column(name = "recovery_lease_until")
    private LocalDateTime recoveryLeaseUntil;

    @Column(name = "last_recovery_error", length = 500)
    private String lastRecoveryError;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (paymentMethod == null) {
            paymentMethod = PaymentMethod.WALLET;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public void setProviderReference(String providerReference) {
        this.providerReference = providerReference;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public String getProviderPaymentId() {
        return providerPaymentId;
    }

    public void setProviderPaymentId(String providerPaymentId) {
        this.providerPaymentId = providerPaymentId;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Integer getRecoveryAttempts() {
        return recoveryAttempts;
    }

    public void setRecoveryAttempts(Integer recoveryAttempts) {
        this.recoveryAttempts = recoveryAttempts;
    }

    public LocalDateTime getNextRecoveryAt() {
        return nextRecoveryAt;
    }

    public void setNextRecoveryAt(LocalDateTime nextRecoveryAt) {
        this.nextRecoveryAt = nextRecoveryAt;
    }

    public String getRecoveryLeaseOwner() {
        return recoveryLeaseOwner;
    }

    public void setRecoveryLeaseOwner(String recoveryLeaseOwner) {
        this.recoveryLeaseOwner = recoveryLeaseOwner;
    }

    public LocalDateTime getRecoveryLeaseUntil() {
        return recoveryLeaseUntil;
    }

    public void setRecoveryLeaseUntil(LocalDateTime recoveryLeaseUntil) {
        this.recoveryLeaseUntil = recoveryLeaseUntil;
    }

    public String getLastRecoveryError() {
        return lastRecoveryError;
    }

    public void setLastRecoveryError(String lastRecoveryError) {
        this.lastRecoveryError = lastRecoveryError;
    }

    public void transitionTo(PaymentStatus nextStatus) {
        if (this.status == PaymentStatus.PENDING
                && nextStatus == PaymentStatus.PROCESSING) {

            this.status = nextStatus;
            this.nextRecoveryAt = this.paymentMethod == PaymentMethod.UPI
                    ? LocalDateTime.now().plusSeconds(5)
                    : LocalDateTime.now().plusMinutes(2);
            return;
        }

        if (this.status == PaymentStatus.PROCESSING
                && (nextStatus == PaymentStatus.SUCCESS
                || nextStatus == PaymentStatus.FAILED
                || nextStatus == PaymentStatus.REQUIRES_RECONCILIATION)) {

            this.status = nextStatus;
            this.nextRecoveryAt = null;
            this.recoveryLeaseOwner = null;
            this.recoveryLeaseUntil = null;
            return;
        }

        if (this.status == PaymentStatus.REQUIRES_RECONCILIATION
                && this.paymentMethod == PaymentMethod.UPI
                && (nextStatus == PaymentStatus.SUCCESS
                || nextStatus == PaymentStatus.FAILED)) {

            this.status = nextStatus;
            this.nextRecoveryAt = null;
            this.recoveryLeaseOwner = null;
            this.recoveryLeaseUntil = null;
            return;
        }

        throw new IllegalStateException(
                "Invalid payment status transition: "
                        + this.status + " -> " + nextStatus
        );
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
