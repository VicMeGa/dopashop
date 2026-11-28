package com.victor.demo.security;

import com.victor.demo.config.MercadoPagoProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

@Component
public class MercadoPagoSignatureValidator {

    private static final long TOLERANCE_MILLIS = 300_000L;

    private final MercadoPagoProperties properties;

    public MercadoPagoSignatureValidator(MercadoPagoProperties properties) {
        this.properties = properties;
    }

    public void validate(String xSignature, String xRequestId, String dataId) {
        String secret = properties.getWebhookSecret();
        if (secret == null || secret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Webhook de Mercado Pago sin configurar");
        }
        if (xSignature == null || xSignature.isBlank() || dataId == null || dataId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Firma de webhook inválida");
        }

        Map<String, String> parts = parse(xSignature);
        String ts = parts.get("ts");
        String v1 = parts.get("v1");
        if (ts == null || v1 == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Firma de webhook inválida");
        }

        try {
            long tsMillis = ts.length() >= 13 ? Long.parseLong(ts) : Long.parseLong(ts) * 1000;
            if (Math.abs(System.currentTimeMillis() - tsMillis) > TOLERANCE_MILLIS) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Webhook vencido");
            }
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Firma de webhook inválida");
        }

        StringBuilder manifest = new StringBuilder();
        manifest.append("id:").append(dataId).append(";");
        if (xRequestId != null && !xRequestId.isBlank()) {
            manifest.append("request-id:").append(xRequestId).append(";");
        }
        manifest.append("ts:").append(ts).append(";");

        String expected = hmacHex(manifest.toString(), secret);
        boolean valid = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                v1.toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Firma de webhook inválida");
        }
    }

    private Map<String, String> parse(String header) {
        Map<String, String> values = new HashMap<>();
        for (String part : header.split(",")) {
            int index = part.indexOf('=');
            if (index <= 0) continue;
            values.put(part.substring(0, index).trim(), part.substring(index + 1).trim());
        }
        return values;
    }

    private String hmacHex(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo validar la firma", e);
        }
    }
}
