package com.victor.demo.controller;

import com.victor.demo.dto.request.CreatePaymentSessionRequest;
import com.victor.demo.dto.request.HostedPayRequest;
import com.victor.demo.dto.request.SaveCardRequest;
import com.victor.demo.dto.response.HostedBootstrapResponse;
import com.victor.demo.dto.response.PaymentResultResponse;
import com.victor.demo.dto.response.PaymentSessionResponse;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.entity.PaymentSession;
import com.victor.demo.service.MercadoPagoPaymentService;
import com.victor.demo.service.PaymentSessionService;
import com.victor.demo.service.SavedCardService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class PaymentFlowController {

    private static final Logger log = LoggerFactory.getLogger(PaymentFlowController.class);

    private final PaymentSessionService paymentSessionService;
    private final MercadoPagoPaymentService paymentService;
    private final SavedCardService savedCardService;

    public PaymentFlowController(PaymentSessionService paymentSessionService,
                                 MercadoPagoPaymentService paymentService,
                                 SavedCardService savedCardService) {
        this.paymentSessionService = paymentSessionService;
        this.paymentService = paymentService;
        this.savedCardService = savedCardService;
    }

    @PostMapping("/api/orders/{id}/payment-session")
    public ResponseEntity<PaymentSessionResponse> createOrderSession(
            @PathVariable Long id,
            @Valid @RequestBody CreatePaymentSessionRequest request) {
        log.info("[CONTROLLER] POST /api/orders/{}/payment-session", id);
        return ResponseEntity.ok(paymentSessionService.createForOrder(id, request.returnUrl()));
    }

    @PostMapping("/api/payment-methods/session")
    public ResponseEntity<PaymentSessionResponse> createCardSession(
            @Valid @RequestBody CreatePaymentSessionRequest request) {
        log.info("[CONTROLLER] POST /api/payment-methods/session");
        return ResponseEntity.ok(paymentSessionService.createForCards(request.returnUrl()));
    }

    @GetMapping("/api/payments/session/{token}")
    public ResponseEntity<HostedBootstrapResponse> bootstrap(@PathVariable String token) {
        log.debug("[CONTROLLER] GET /api/payments/session");
        return ResponseEntity.ok(paymentSessionService.bootstrap(token));
    }

    @PostMapping("/api/payments/session/{token}/pay")
    public ResponseEntity<PaymentResultResponse> pay(@PathVariable String token,
                                                     @Valid @RequestBody HostedPayRequest request) {
        log.info("[CONTROLLER] POST /api/payments/session/pay");
        PaymentResultResponse result = paymentService.pay(token, request);
        if (result == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo confirmar la orden");
        }
        return ResponseEntity.ok(result);
    }

    @PostMapping("/api/payments/session/{token}/cards")
    public ResponseEntity<SavedCardResponse> saveCard(@PathVariable String token,
                                                      @Valid @RequestBody SaveCardRequest request) {
        log.info("[CONTROLLER] POST /api/payments/session/cards");
        PaymentSession session = paymentSessionService.requireSession(token);
        return ResponseEntity.ok(savedCardService.saveCard(
                session.getUser(),
                request.token(),
                request.alias()
        ));
    }
}
