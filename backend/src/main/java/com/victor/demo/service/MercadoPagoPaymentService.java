package com.victor.demo.service;

import com.victor.demo.client.MercadoPagoClient;
import com.victor.demo.client.dto.MpOrderRequest;
import com.victor.demo.client.dto.MpOrderResponse;
import com.victor.demo.config.MercadoPagoProperties;
import com.victor.demo.dto.request.HostedPayRequest;
import com.victor.demo.dto.response.PaymentResultResponse;
import com.victor.demo.entity.Order;
import com.victor.demo.entity.OrderItem;
import com.victor.demo.entity.OrderStatus;
import com.victor.demo.entity.PaymentSession;
import com.victor.demo.entity.PaymentSessionPurpose;
import com.victor.demo.entity.PaymentTransaction;
import com.victor.demo.repository.OrderRepository;
import com.victor.demo.repository.PaymentTransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class MercadoPagoPaymentService {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoPaymentService.class);
    private static final String EXTERNAL_REFERENCE_PREFIX = "dopashop-";

    private final PaymentSessionService paymentSessionService;
    private final MercadoPagoClient mercadoPagoClient;
    private final MercadoPagoProperties properties;
    private final OrderFulfillmentService fulfillmentService;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final OrderRepository orderRepository;

    public MercadoPagoPaymentService(PaymentSessionService paymentSessionService,
                                     MercadoPagoClient mercadoPagoClient,
                                     MercadoPagoProperties properties,
                                     OrderFulfillmentService fulfillmentService,
                                     PaymentTransactionRepository paymentTransactionRepository,
                                     OrderRepository orderRepository) {
        this.paymentSessionService = paymentSessionService;
        this.mercadoPagoClient = mercadoPagoClient;
        this.properties = properties;
        this.fulfillmentService = fulfillmentService;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    public PaymentResultResponse pay(String token, HostedPayRequest request) {
        PaymentSession session = paymentSessionService.requireSession(token);
        if (session.getPurpose() != PaymentSessionPurpose.PAYMENT || session.getOrder() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La sesión no corresponde a un pago");
        }

        String paymentType = request.paymentTypeId() == null
                ? ""
                : request.paymentTypeId().trim().toLowerCase(Locale.ROOT);
        if (!properties.getAllowedPaymentTypes().contains(paymentType)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Solo se aceptan tarjetas de crédito o débito");
        }

        Order order = orderRepository.findByIdForUpdate(session.getOrder().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Orden no encontrada"));
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La orden ya no está pendiente de pago");
        }

        int installments = request.installments() == null ? 1 : request.installments();
        String idempotencyKey = request.idempotencyKey() == null || request.idempotencyKey().isBlank()
                ? UUID.randomUUID().toString()
                : request.idempotencyKey().trim();

        String payerEmail = request.payer() != null
                && request.payer().email() != null
                && !request.payer().email().isBlank()
                ? request.payer().email().trim()
                : order.getUser().getEmail();

        MpOrderRequest.Identification identification =
                request.payer() != null && request.payer().identification() != null
                        ? new MpOrderRequest.Identification(
                                request.payer().identification().type(),
                                request.payer().identification().number())
                        : null;

        MpOrderRequest.Payer payer;
        if (request.savedCard()) {
            String customerId = order.getUser().getMpCustomerId();
            if (customerId == null || customerId.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "No hay un customer de Mercado Pago para la tarjeta guardada");
            }
            payer = new MpOrderRequest.Payer(null, customerId, identification);
        } else {
            payer = new MpOrderRequest.Payer(payerEmail, null, identification);
        }

        List<MpOrderRequest.Item> items = order.getOrderItems().stream()
                .map(this::toItem)
                .toList();

        MpOrderRequest mpRequest = new MpOrderRequest(
                "online",
                "automatic",
                EXTERNAL_REFERENCE_PREFIX + order.getId(),
                money(order.getTotal()),
                payer,
                items,
                new MpOrderRequest.Transactions(List.of(
                        new MpOrderRequest.Payment(
                                money(order.getTotal()),
                                new MpOrderRequest.PaymentMethod(
                                        request.paymentMethodId(),
                                        paymentType,
                                        request.token(),
                                        installments
                                )
                        )
                ))
        );

        MpOrderResponse mpOrder = mercadoPagoClient.createAutomaticOrder(mpRequest, idempotencyKey);
        log.info("Pago MP creado orderId={} mpOrderId={} status={}",
                order.getId(), mpOrder.id(), mpOrder.status());
        return fulfillmentService.apply(order.getId(), mpOrder, idempotencyKey);
    }

    @Transactional
    public PaymentResultResponse handleWebhook(MpOrderResponse mpOrder) {
        Long orderId = parseExternalReference(mpOrder.external_reference());
        if (orderId == null) {
            orderId = paymentTransactionRepository.findByMpOrderId(mpOrder.id())
                    .map(PaymentTransaction::getOrder)
                    .map(Order::getId)
                    .orElse(null);
        }
        if (orderId == null) {
            log.warn("Webhook MP sin orden local mpOrderId={} externalReference={}",
                    mpOrder.id(), mpOrder.external_reference());
            return null;
        }
        return fulfillmentService.apply(orderId, mpOrder, null);
    }

    private MpOrderRequest.Item toItem(OrderItem item) {
        return new MpOrderRequest.Item(
                item.getProductTitle(),
                item.getQuantity(),
                money(item.getUnitPrice())
        );
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private Long parseExternalReference(String externalReference) {
        if (externalReference == null || !externalReference.startsWith(EXTERNAL_REFERENCE_PREFIX)) {
            return null;
        }
        try {
            return Long.parseLong(externalReference.substring(EXTERNAL_REFERENCE_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
