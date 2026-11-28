package com.victor.demo.service;

import com.victor.demo.entity.Order;
import com.victor.demo.entity.OrderStatus;
import com.victor.demo.entity.PaymentTransaction;
import com.victor.demo.entity.PaymentTransactionStatus;
import com.victor.demo.repository.OrderRepository;
import com.victor.demo.repository.PaymentTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PaymentExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpirationScheduler.class);

    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final PaymentSessionService paymentSessionService;

    public PaymentExpirationScheduler(OrderRepository orderRepository,
                                      PaymentTransactionRepository paymentTransactionRepository,
                                      PaymentSessionService paymentSessionService) {
        this.orderRepository = orderRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.paymentSessionService = paymentSessionService;
    }

    @Scheduled(fixedDelayString = "${mp.cleanup-interval-ms:3600000}")
    @Transactional
    public void cleanup() {
        paymentSessionService.deleteExpired();
        List<Order> expired = orderRepository.findByStatusAndExpiresAtBefore(
                OrderStatus.PENDING, LocalDateTime.now());
        for (Order order : expired) {
            List<PaymentTransaction> transactions =
                    paymentTransactionRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
            boolean inFlight = transactions.stream().anyMatch(tx ->
                    tx.getStatus() == PaymentTransactionStatus.PENDING
                            || tx.getStatus() == PaymentTransactionStatus.PROCESSING
                            || tx.getStatus() == PaymentTransactionStatus.APPROVED);
            if (inFlight) continue;
            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
            log.info("Orden expirada y cancelada orderId={}", order.getId());
        }
    }
}
