package com.victor.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveCardRequest(
        @NotBlank(message = "El token de la tarjeta es obligatorio") String token,
        @Size(max = 255, message = "El alias no puede superar los 255 caracteres") String alias
) {}
