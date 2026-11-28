package com.victor.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePaymentSessionRequest(
        @NotBlank(message = "La URL de retorno es obligatoria")
        @Size(max = 500, message = "La URL de retorno es demasiado larga")
        String returnUrl
) {}
