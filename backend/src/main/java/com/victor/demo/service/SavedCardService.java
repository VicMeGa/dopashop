package com.victor.demo.service;

import com.victor.demo.client.MercadoPagoClient;
import com.victor.demo.client.dto.MpCard;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.dto.response.SavedCardsResponse;
import com.victor.demo.entity.SavedCard;
import com.victor.demo.entity.User;
import com.victor.demo.mapper.SavedCardMapper;
import com.victor.demo.repository.SavedCardRepository;
import com.victor.demo.repository.UserRepository;
import com.victor.demo.security.CurrentUserProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class SavedCardService {

    private static final Logger log = LoggerFactory.getLogger(SavedCardService.class);

    private final SavedCardRepository savedCardRepository;
    private final UserRepository userRepository;
    private final MercadoPagoClient mercadoPagoClient;
    private final CurrentUserProvider currentUserProvider;

    public SavedCardService(SavedCardRepository savedCardRepository,
                            UserRepository userRepository,
                            MercadoPagoClient mercadoPagoClient,
                            CurrentUserProvider currentUserProvider) {
        this.savedCardRepository = savedCardRepository;
        this.userRepository = userRepository;
        this.mercadoPagoClient = mercadoPagoClient;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional(readOnly = true)
    public SavedCardsResponse findAllForCurrentUser() {
        User user = currentUserProvider.getCurrentUser();
        if (user.getMpCustomerId() == null || user.getMpCustomerId().isBlank()) {
            return new SavedCardsResponse(null, List.of());
        }
        return new SavedCardsResponse(user.getMpCustomerId(), localForUser(user));
    }

    @Transactional
    public SavedCardResponse saveCard(User user, String token, String alias) {
        User managed = userRepository.findById(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Usuario no encontrado"));
        String customerId = ensureCustomer(managed);
        MpCard mpCard = mercadoPagoClient.saveCard(customerId, token);
        if (mpCard == null || mpCard.id() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Mercado Pago no devolvió la tarjeta guardada");
        }

        SavedCard card = savedCardRepository.findByUserIdAndMpCardId(managed.getId(), mpCard.id())
                .orElseGet(() -> {
                    SavedCard created = new SavedCard();
                    created.setUser(managed);
                    return created;
                });
        SavedCardMapper.fromMpCard(card, mpCard, alias);
        savedCardRepository.save(card);
        log.info("Tarjeta guardada cardId={} userId={}", card.getId(), managed.getId());
        return SavedCardMapper.toResponse(card);
    }

    @Transactional
    public void deleteForCurrentUser(Long id) {
        User user = currentUserProvider.getCurrentUser();
        SavedCard card = savedCardRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Tarjeta no encontrada"));
        if (user.getMpCustomerId() != null && !user.getMpCustomerId().isBlank()) {
            try {
                mercadoPagoClient.deleteCard(user.getMpCustomerId(), card.getMpCardId());
            } catch (RuntimeException e) {
                log.warn("No se pudo eliminar la tarjeta en Mercado Pago; se elimina localmente cardId={}",
                        id);
            }
        }
        savedCardRepository.delete(card);
        log.info("Tarjeta eliminada cardId={} userId={}", id, user.getId());
    }

    @Transactional(readOnly = true)
    public List<SavedCardResponse> localForUser(User user) {
        return savedCardRepository.findByUserId(user.getId()).stream()
                .map(SavedCardMapper::toResponse)
                .toList();
    }

    @Transactional
    public String ensureCustomer(User user) {
        if (user.getMpCustomerId() != null && !user.getMpCustomerId().isBlank()) {
            return user.getMpCustomerId();
        }
        String customerId = mercadoPagoClient.searchCustomerIdByEmail(user.getEmail())
                .orElseGet(() -> mercadoPagoClient.createCustomer(user.getEmail()));
        user.setMpCustomerId(customerId);
        userRepository.save(user);
        log.info("Customer de Mercado Pago asignado userId={}", user.getId());
        return customerId;
    }

}
