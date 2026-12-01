package com.victor.demo.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record HostedBootstrapResponse(
        Long orderId,
        String purpose,
        BigDecimal total,
        String currency,
        String publicKey,
        String locale,
        String customerId,
        List<SavedCardResponse> cards,
        String returnUrl
) {}
