package com.victor.demo.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MpOrderResponse(
        String id,
        String status,
        String status_detail,
        String total_amount,
        String external_reference,
        Transactions transactions
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Transactions(List<Payment> payments) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Payment(
            String id,
            String status,
            String status_detail,
            PaymentMethod payment_method
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentMethod(String id, String type, Integer installments) {}
}
