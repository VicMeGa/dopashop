package com.victor.demo.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.victor.demo.client.MercadoPagoClient;
import com.victor.demo.client.dto.MpOrderResponse;
import com.victor.demo.security.MercadoPagoSignatureValidator;
import com.victor.demo.service.MercadoPagoPaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/payments")
public class PaymentWebhookController {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookController.class);

    private final MercadoPagoSignatureValidator signatureValidator;
    private final MercadoPagoClient mercadoPagoClient;
    private final MercadoPagoPaymentService paymentService;

    public PaymentWebhookController(MercadoPagoSignatureValidator signatureValidator,
                                    MercadoPagoClient mercadoPagoClient,
                                    MercadoPagoPaymentService paymentService) {
        this.signatureValidator = signatureValidator;
        this.mercadoPagoClient = mercadoPagoClient;
        this.paymentService = paymentService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> receive(
            @RequestHeader(value = "x-signature", required = false) String xSignature,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId,
            @RequestParam(value = "data.id", required = false) String dataId,
            @RequestParam(value = "type", required = false) String type,
            @RequestBody(required = false) JsonNode body) {

        String resolvedDataId = dataId;
        String resolvedType = type;
        if (body != null) {
            if (resolvedDataId == null || resolvedDataId.isBlank()) {
                resolvedDataId = body.path("data").path("id").asText(null);
            }
            if (resolvedType == null || resolvedType.isBlank()) {
                resolvedType = body.path("type").asText(null);
            }
        }

        if (resolvedDataId == null || resolvedDataId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook sin data.id");
        }
        signatureValidator.validate(xSignature, xRequestId, resolvedDataId);

        if (!"order".equalsIgnoreCase(resolvedType)) {
            log.debug("Webhook MP ignorado type={} dataId={}", resolvedType, resolvedDataId);
            return ResponseEntity.ok().build();
        }

        MpOrderResponse mpOrder = mercadoPagoClient.getOrder(resolvedDataId);
        paymentService.handleWebhook(mpOrder);
        return ResponseEntity.ok().build();
    }
}
