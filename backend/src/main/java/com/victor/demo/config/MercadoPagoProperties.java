package com.victor.demo.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "mp")
public class MercadoPagoProperties {

    private String accessToken = "";
    private String publicKey = "";
    private String webhookSecret = "";
    private String notificationUrl = "";
    private String apiBaseUrl = "https://api.mercadopago.com";
    private String country = "MX";
    private String currency = "MXN";
    private List<String> allowedReturnOrigins = new ArrayList<>(List.of(
            "http://localhost:5173",
            "dopashop://payment-result"
    ));
    private List<String> allowedPaymentTypes = new ArrayList<>(List.of(
            "credit_card",
            "debit_card"
    ));
    private int sessionExpirationMinutes = 30;
    private int orderExpirationHours = 24;
}
