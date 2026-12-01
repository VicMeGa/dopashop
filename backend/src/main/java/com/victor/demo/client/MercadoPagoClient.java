package com.victor.demo.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.victor.demo.client.dto.MpCard;
import com.victor.demo.client.dto.MpCustomer;
import com.victor.demo.client.dto.MpError;
import com.victor.demo.client.dto.MpOrderRequest;
import com.victor.demo.client.dto.MpOrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class MercadoPagoClient {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;

    public MercadoPagoClient(RestClient mercadoPagoRestClient) {
        this.restClient = mercadoPagoRestClient;
    }

    public MpOrderResponse createAutomaticOrder(MpOrderRequest request, String idempotencyKey) {
        try {
            return restClient.post()
                    .uri("/v1/orders")
                    .header("X-Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(MpOrderResponse.class);
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public MpOrderResponse getOrder(String mpOrderId) {
        try {
            return restClient.get()
                    .uri("/v1/orders/{id}", mpOrderId)
                    .retrieve()
                    .body(MpOrderResponse.class);
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public Optional<String> searchCustomerIdByEmail(String email) {
        try {
            MpCustomer.Search search = restClient.get()
                    .uri(builder -> builder.path("/v1/customers/search")
                            .queryParam("email", email)
                            .build())
                    .retrieve()
                    .body(MpCustomer.Search.class);
            if (search == null || search.results() == null) return Optional.empty();
            return search.results().stream()
                    .map(MpCustomer::id)
                    .filter(id -> id != null && !id.isBlank())
                    .findFirst();
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public String createCustomer(String email) {
        try {
            MpCustomer customer = restClient.post()
                    .uri("/v1/customers")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email))
                    .retrieve()
                    .body(MpCustomer.class);
            if (customer == null || customer.id() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Mercado Pago no devolvió el customer");
            }
            return customer.id();
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public List<MpCard> listCards(String customerId) {
        try {
            List<MpCard> cards = restClient.get()
                    .uri("/v1/customers/{id}/cards", customerId)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return cards != null ? cards : List.of();
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public MpCard saveCard(String customerId, String token) {
        try {
            return restClient.post()
                    .uri("/v1/customers/{id}/cards", customerId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("token", token))
                    .retrieve()
                    .body(MpCard.class);
        } catch (RestClientResponseException e) {
            throw apiError(e);
        }
    }

    public void deleteCard(String customerId, String cardId) {
        try {
            restClient.delete()
                    .uri("/v1/customers/{customerId}/cards/{cardId}", customerId, cardId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) return;
            throw apiError(e);
        }
    }

    private ResponseStatusException apiError(RestClientResponseException e) {
        String message = "Error al comunicarse con Mercado Pago";
        String raw = e.getResponseBodyAsString();
        if (raw != null && !raw.isBlank()) {
            log.warn("Mercado Pago respondió {}: {}", e.getStatusCode().value(),
                    raw.length() > 1500 ? raw.substring(0, 1500) : raw);
        }
        try {
            MpError error = MAPPER.readValue(e.getResponseBodyAsString(), MpError.class);
            if (error.message() != null && !error.message().isBlank()) {
                message = error.message();
            } else if (error.error() != null && !error.error().isBlank()) {
                message = error.error();
            } else if (error.errors() != null && !error.errors().isEmpty()) {
                MpError.Detail detail = error.errors().get(0);
                message = detail.details() != null && !detail.details().isEmpty()
                        ? detail.details().get(0)
                        : detail.message();
            }
        } catch (Exception ignored) {
        }
        log.warn("Mercado Pago respondió {}: {}", e.getStatusCode().value(), message);
        HttpStatus status = e.getStatusCode().is4xxClientError()
                ? HttpStatus.UNPROCESSABLE_ENTITY
                : HttpStatus.BAD_GATEWAY;
        return new ResponseStatusException(status, message);
    }
}
