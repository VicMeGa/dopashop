package com.victor.demo.dto.response;

public record SavedCardResponse(
        Long id,
        String mpCardId,
        String alias,
        String cardLastFour,
        String cardBrand,
        String paymentTypeId,
        Integer expirationMonth,
        Integer expirationYear
) {}
