package com.victor.demo.dto.response;

public record PaymentResultResponse(
        Long orderId,
        String mpOrderId,
        String mpStatus,
        String mpStatusDetail,
        String status,
        String message,
        OrderResponse order
) {}
