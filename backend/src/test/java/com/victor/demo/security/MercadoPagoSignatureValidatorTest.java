package com.victor.demo.security;

import com.victor.demo.config.MercadoPagoProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MercadoPagoSignatureValidatorTest {

    private static final String SECRET = "test_webhook_secret";

    private MercadoPagoSignatureValidator validator;

    @BeforeEach
    void setUp() {
        MercadoPagoProperties properties = new MercadoPagoProperties();
        properties.setWebhookSecret(SECRET);
        validator = new MercadoPagoSignatureValidator(properties);
    }

    @Test
    void acceptsValidSignature() {
        long ts = Instant.now().toEpochMilli();
        String dataId = "ORD123";
        String requestId = "req-1";
        String signature = "ts=" + ts + ",v1=" + hmac(dataId, requestId, ts);

        assertThatCode(() -> validator.validate(signature, requestId, dataId))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidSignature() {
        long ts = Instant.now().toEpochMilli();
        String signature = "ts=" + ts + ",v1=deadbeef";

        assertThatThrownBy(() -> validator.validate(signature, "req-1", "ORD123"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode().value()).isEqualTo(401));
    }

    @Test
    void rejectsExpiredSignature() {
        long ts = Instant.now().minusSeconds(600).toEpochMilli();
        String requestId = "req-1";
        String signature = "ts=" + ts + ",v1=" + hmac("ORD123", requestId, ts);

        assertThatThrownBy(() -> validator.validate(signature, requestId, "ORD123"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode().value()).isEqualTo(401));
    }

    private String hmac(String dataId, String requestId, long ts) {
        try {
            String manifest = "id:" + dataId + ";request-id:" + requestId + ";ts:" + ts + ";";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
