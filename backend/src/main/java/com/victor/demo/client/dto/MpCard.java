package com.victor.demo.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MpCard(
        String id,
        String last_four_digits,
        Integer expiration_month,
        Integer expiration_year,
        PaymentMethod payment_method,
        Issuer issuer
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentMethod(String id, String name, String payment_type_id) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Issuer(String id, String name) {}
}
