package com.victor.demo.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = {"order"})
@Entity
@Table(name = "payment_transaction")
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentTransactionStatus status = PaymentTransactionStatus.PENDING;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "mp_order_id", length = 64, unique = true)
    private String mpOrderId;

    @Column(name = "mp_payment_id", length = 64)
    private String mpPaymentId;

    @Column(name = "mp_status", length = 64)
    private String mpStatus;

    @Column(name = "mp_status_detail", length = 128)
    private String mpStatusDetail;

    @Column(name = "payment_method_id", length = 64)
    private String paymentMethodId;

    @Column(name = "installments")
    private Integer installments;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "mp_customer_id", length = 64)
    private String mpCustomerId;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
