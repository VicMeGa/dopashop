package com.victor.demo.service;

import com.victor.demo.client.dto.MpOrderResponse;
import com.victor.demo.dto.response.OrderResponse;
import com.victor.demo.dto.response.PaymentResultResponse;
import com.victor.demo.entity.Order;
import com.victor.demo.entity.OrderItem;
import com.victor.demo.entity.OrderStatus;
import com.victor.demo.entity.PaymentTransaction;
import com.victor.demo.entity.PaymentTransactionStatus;
import com.victor.demo.entity.Shipment;
import com.victor.demo.entity.ShipmentStatus;
import com.victor.demo.mapper.OrderMapper;
import com.victor.demo.repository.OrderRepository;
import com.victor.demo.repository.PaymentTransactionRepository;
import com.victor.demo.repository.ProductRepository;
import com.victor.demo.repository.ShipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class OrderFulfillmentService {

    private static final Logger log = LoggerFactory.getLogger(OrderFulfillmentService.class);

    private final OrderRepository orderRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final ProductRepository productRepository;
    private final ShipmentRepository shipmentRepository;
    private final CartService cartService;
    private final SecureRandom secureRandom = new SecureRandom();

    public OrderFulfillmentService(OrderRepository orderRepository,
                                   PaymentTransactionRepository paymentTransactionRepository,
                                   ProductRepository productRepository,
                                   ShipmentRepository shipmentRepository,
                                   CartService cartService) {
        this.orderRepository = orderRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.productRepository = productRepository;
        this.shipmentRepository = shipmentRepository;
        this.cartService = cartService;
    }

    @Transactional
    public PaymentResultResponse apply(Long orderId, MpOrderResponse mpOrder, String idempotencyKey) {
        Order order = orderRepository.findByIdForUpdate(orderId).orElse(null);
        if (order == null) {
            log.warn("Fulfillment: orden local {} no encontrada", orderId);
            return null;
        }

        MpOrderResponse.Payment payment = firstPayment(mpOrder);
        PaymentTransaction tx = paymentTransactionRepository.findByMpOrderId(mpOrder.id())
                .orElseGet(PaymentTransaction::new);
        tx.setOrder(order);
        tx.setAmount(order.getTotal());
        tx.setMpOrderId(mpOrder.id());
        tx.setMpPaymentId(payment != null ? payment.id() : null);
        tx.setMpStatus(mpOrder.status());
        tx.setMpStatusDetail(mpOrder.status_detail());
        tx.setPaymentMethodId(payment != null && payment.payment_method() != null
                ? payment.payment_method().id()
                : null);
        tx.setInstallments(payment != null && payment.payment_method() != null
                ? payment.payment_method().installments()
                : null);
        tx.setMpCustomerId(order.getUser().getMpCustomerId());
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            tx.setIdempotencyKey(idempotencyKey);
        }

        if (tx.getStatus() == PaymentTransactionStatus.APPROVED
                && order.getStatus() == OrderStatus.CONFIRMED) {
            return result(order, mpOrder, tx, "Pago ya acreditado");
        }

        String status = mpOrder.status() == null ? "" : mpOrder.status();
        String message;
        switch (status) {
            case "processed" -> {
                if (!amountMatches(order, mpOrder)) {
                    tx.setStatus(PaymentTransactionStatus.REJECTED);
                    tx.setProcessedAt(LocalDateTime.now());
                    tx.setMpStatusDetail("monto_no_coincide");
                    paymentTransactionRepository.save(tx);
                    log.error("Fulfillment: monto MP {} no coincide con orden {} ({})",
                            mpOrder.total_amount(), order.getId(), order.getTotal());
                    message = "El monto del pago no coincide con la orden. Contactá a soporte.";
                } else if (order.getStatus() == OrderStatus.CONFIRMED) {
                    tx.setStatus(PaymentTransactionStatus.APPROVED);
                    tx.setProcessedAt(LocalDateTime.now());
                    paymentTransactionRepository.save(tx);
                    message = "Pago ya acreditado";
                } else if (!decrementStock(order)) {
                    order.setStatus(OrderStatus.CANCELLED);
                    tx.setStatus(PaymentTransactionStatus.REJECTED);
                    tx.setMpStatusDetail("sin_stock");
                    tx.setProcessedAt(LocalDateTime.now());
                    orderRepository.save(order);
                    paymentTransactionRepository.save(tx);
                    log.error("Fulfillment: pago aprobado sin stock orderId={} mpOrderId={}",
                            order.getId(), mpOrder.id());
                    message = "El pago fue aprobado pero ya no hay stock. Requiere reembolso.";
                } else {
                    order.setStatus(OrderStatus.CONFIRMED);
                    if (order.getShipment() == null) {
                        Shipment shipment = new Shipment();
                        shipment.setOrder(order);
                        shipment.setStatus(ShipmentStatus.PENDING);
                        shipment.setTrackingCode(generateTrackingCode());
                        shipmentRepository.save(shipment);
                        order.setShipment(shipment);
                    }
                    tx.setStatus(PaymentTransactionStatus.APPROVED);
                    tx.setProcessedAt(LocalDateTime.now());
                    orderRepository.save(order);
                    paymentTransactionRepository.save(tx);
                    cartService.clearForUser(order.getUser().getId());
                    log.info("Fulfillment: pago acreditado orderId={} mpOrderId={}",
                            order.getId(), mpOrder.id());
                    message = "Pago aprobado";
                }
            }
            case "processing", "action_required" -> {
                tx.setStatus(PaymentTransactionStatus.PROCESSING);
                paymentTransactionRepository.save(tx);
                message = "Pago en proceso";
            }
            case "failed", "canceled", "expired" -> {
                tx.setStatus(PaymentTransactionStatus.REJECTED);
                tx.setProcessedAt(LocalDateTime.now());
                paymentTransactionRepository.save(tx);
                message = "Pago rechazado o cancelado";
            }
            case "refunded", "charged_back" -> {
                tx.setStatus(PaymentTransactionStatus.REFUNDED);
                tx.setProcessedAt(LocalDateTime.now());
                paymentTransactionRepository.save(tx);
                log.warn("Fulfillment: pago reembolsado/contracargo orderId={} estado={}",
                        order.getId(), mpOrder.status());
                message = "Pago reembolsado o en disputa";
            }
            default -> {
                tx.setStatus(PaymentTransactionStatus.PENDING);
                paymentTransactionRepository.save(tx);
                message = "Pago pendiente";
            }
        }

        return result(order, mpOrder, tx, message);
    }

    private PaymentResultResponse result(Order order,
                                         MpOrderResponse mpOrder,
                                         PaymentTransaction tx,
                                         String message) {
        OrderResponse orderResponse = OrderMapper.toResponse(order);
        return new PaymentResultResponse(
                order.getId(),
                mpOrder.id(),
                mpOrder.status(),
                mpOrder.status_detail(),
                tx.getStatus().name(),
                message,
                orderResponse
        );
    }

    private MpOrderResponse.Payment firstPayment(MpOrderResponse mpOrder) {
        if (mpOrder == null || mpOrder.transactions() == null
                || mpOrder.transactions().payments() == null
                || mpOrder.transactions().payments().isEmpty()) {
            return null;
        }
        return mpOrder.transactions().payments().get(0);
    }

    private boolean amountMatches(Order order, MpOrderResponse mpOrder) {
        if (mpOrder.total_amount() == null) return false;
        try {
            BigDecimal mpTotal = new BigDecimal(mpOrder.total_amount()).setScale(2, RoundingMode.HALF_UP);
            return order.getTotal().setScale(2, RoundingMode.HALF_UP).compareTo(mpTotal) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean decrementStock(Order order) {
        List<OrderItem> items = order.getOrderItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();
        for (OrderItem item : items) {
            int updated = productRepository.decrementStock(item.getProduct().getId(), item.getQuantity());
            if (updated == 0) {
                log.error("Fulfillment: stock insuficiente productId={} orderId={}",
                        item.getProduct().getId(), order.getId());
                return false;
            }
        }
        return true;
    }

    private String generateTrackingCode() {
        byte[] bytes = new byte[8];
        secureRandom.nextBytes(bytes);
        StringBuilder sb = new StringBuilder("TRK-");
        for (byte b : bytes) {
            sb.append(Integer.toHexString((b & 0xFF) + 0x100).substring(1, 3));
        }
        return sb.toString().toUpperCase();
    }
}
