package com.victor.demo.repository;

import com.victor.demo.entity.PaymentSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PaymentSessionRepository extends JpaRepository<PaymentSession, Long> {
    @EntityGraph(attributePaths = {"user", "order"})
    Optional<PaymentSession> findByTokenHash(String tokenHash);
    void deleteByExpiresAtBefore(LocalDateTime cutoff);
}
