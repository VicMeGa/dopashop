package com.victor.demo.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MpOrderRequest(
        String type,
        String processing_mode,
        String external_reference,
        String total_amount,
        Payer payer,
        List<Item> items,
        Transactions transactions
) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Payer(String email, String customer_id, Identification identification) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Identification(String type, String number) {}

    public record Item(String title, Integer quantity, String unit_price) {}

    public record Transactions(List<Payment> payments) {}

    public record Payment(String amount, PaymentMethod payment_method) {}

    public record PaymentMethod(String id, String type, String token, Integer installments) {}
}
