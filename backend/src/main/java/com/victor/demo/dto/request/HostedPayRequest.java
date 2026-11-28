package com.victor.demo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record HostedPayRequest(
        @NotBlank(message = "El token de la tarjeta es obligatorio") String token,
        @NotBlank(message = "El método de pago es obligatorio") String paymentMethodId,
        @NotBlank(message = "El tipo de pago es obligatorio") String paymentTypeId,
        @Min(value = 1, message = "Las cuotas mínimas son 1")
        @Max(value = 36, message = "Las cuotas máximas son 36")
        Integer installments,
        @Valid Payer payer,
        boolean savedCard,
        @Size(max = 128, message = "La clave de idempotencia es demasiado larga")
        String idempotencyKey
) {
    public record Payer(String email, Identification identification) {}

    public record Identification(String type, String number) {}
}
