package com.victor.demo.repository;

import com.victor.demo.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    List<PaymentTransaction> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    Optional<PaymentTransaction> findByMpOrderId(String mpOrderId);
    boolean existsByOrderIdAndStatus(Long orderId, com.victor.demo.entity.PaymentTransactionStatus status);
}
