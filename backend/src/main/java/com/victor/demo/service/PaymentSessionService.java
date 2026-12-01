package com.victor.demo.service;

import com.victor.demo.config.MercadoPagoProperties;
import com.victor.demo.dto.response.HostedBootstrapResponse;
import com.victor.demo.dto.response.PaymentSessionResponse;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.entity.Order;
import com.victor.demo.entity.OrderStatus;
import com.victor.demo.entity.PaymentSession;
import com.victor.demo.entity.PaymentSessionPurpose;
import com.victor.demo.entity.User;
import com.victor.demo.repository.OrderRepository;
import com.victor.demo.repository.PaymentSessionRepository;
import com.victor.demo.security.CurrentUserProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Service
public class PaymentSessionService {

    private final PaymentSessionRepository paymentSessionRepository;
    private final OrderRepository orderRepository;
    private final SavedCardService savedCardService;
    private final CurrentUserProvider currentUserProvider;
    private final MercadoPagoProperties properties;
    private final String publicBaseUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public PaymentSessionService(PaymentSessionRepository paymentSessionRepository,
                                 OrderRepository orderRepository,
                                 SavedCardService savedCardService,
                                 CurrentUserProvider currentUserProvider,
                                 MercadoPagoProperties properties,
                                 @Value("${app.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.paymentSessionRepository = paymentSessionRepository;
        this.orderRepository = orderRepository;
        this.savedCardService = savedCardService;
        this.currentUserProvider = currentUserProvider;
        this.properties = properties;
        this.publicBaseUrl = publicBaseUrl.endsWith("/")
                ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1)
                : publicBaseUrl;
    }

    @Transactional
    public PaymentSessionResponse createForOrder(Long orderId, String returnUrl) {
        User user = currentUserProvider.getCurrentUser();
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Orden no encontrada"));
        if (!order.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La orden no pertenece al usuario actual");
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La orden ya no está pendiente de pago");
        }
        return create(user, order, PaymentSessionPurpose.PAYMENT, returnUrl);
    }

    @Transactional
    public PaymentSessionResponse createForCards(String returnUrl) {
        User user = currentUserProvider.getCurrentUser();
        return create(user, null, PaymentSessionPurpose.CARD_SETUP, returnUrl);
    }

    @Transactional(readOnly = true)
    public HostedBootstrapResponse bootstrap(String token) {
        PaymentSession session = requireSession(token);
        User user = session.getUser();
        Order order = session.getOrder();
        List<SavedCardResponse> cards = savedCardService.localForUser(user);
        return new HostedBootstrapResponse(
                order != null ? order.getId() : null,
                session.getPurpose().name(),
                order != null ? order.getTotal() : null,
                properties.getCurrency(),
                properties.getPublicKey(),
                "es-" + properties.getCountry(),
                user.getMpCustomerId(),
                cards,
                session.getReturnUrl()
        );
    }

    @Transactional(readOnly = true)
    public PaymentSession requireSession(String token) {
        validateTokenFormat(token);
        PaymentSession session = paymentSessionRepository.findByTokenHash(hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Sesión de pago no encontrada"));
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "La sesión de pago expiró");
        }
        return session;
    }

    @Transactional
    public void deleteExpired() {
        paymentSessionRepository.deleteByExpiresAtBefore(LocalDateTime.now());
    }

    private PaymentSessionResponse create(User user,
                                          Order order,
                                          PaymentSessionPurpose purpose,
                                          String returnUrl) {
        validateReturnUrl(returnUrl);
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PaymentSession session = new PaymentSession();
        session.setTokenHash(hash(token));
        session.setUser(user);
        session.setOrder(order);
        session.setPurpose(purpose);
        session.setReturnUrl(returnUrl.trim());
        session.setExpiresAt(LocalDateTime.now().plusMinutes(properties.getSessionExpirationMinutes()));
        paymentSessionRepository.save(session);

        String path = "/pay.html?token=" + token;
        return new PaymentSessionResponse(token, publicBaseUrl + path, path, session.getExpiresAt());
    }

    private void validateReturnUrl(String returnUrl) {
        if (returnUrl == null || returnUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta la URL de retorno");
        }
        String candidate = returnUrl.trim();
        for (String allowed : properties.getAllowedReturnOrigins()) {
            if (candidate.equals(allowed)
                    || candidate.startsWith(allowed + "/")
                    || candidate.startsWith(allowed + "?")
                    || (allowed.startsWith("dopashop://") && candidate.startsWith(allowed))) {
                return;
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "URL de retorno no permitida");
    }

    private void validateTokenFormat(String token) {
        if (token == null || token.isBlank() || token.length() < 20 || token.length() > 100) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sesión de pago no encontrada");
        }
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo hashear la sesión", e);
        }
    }
}
