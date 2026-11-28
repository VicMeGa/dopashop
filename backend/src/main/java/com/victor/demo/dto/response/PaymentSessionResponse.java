package com.victor.demo.dto.response;

import java.time.LocalDateTime;

public record PaymentSessionResponse(
        String token,
        String paymentUrl,
        String paymentPath,
        LocalDateTime expiresAt
) {}
