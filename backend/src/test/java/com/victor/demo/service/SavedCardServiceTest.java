package com.victor.demo.service;

import com.victor.demo.client.MercadoPagoClient;
import com.victor.demo.client.dto.MpCard;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.dto.response.SavedCardsResponse;
import com.victor.demo.entity.SavedCard;
import com.victor.demo.entity.User;
import com.victor.demo.repository.SavedCardRepository;
import com.victor.demo.repository.UserRepository;
import com.victor.demo.security.CurrentUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedCardServiceTest {

    @Mock private SavedCardRepository savedCardRepository;
    @Mock private UserRepository userRepository;
    @Mock private MercadoPagoClient mercadoPagoClient;
    @Mock private CurrentUserProvider currentUserProvider;
    @InjectMocks private SavedCardService service;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
    }

    @Test
    void saveCardCreatesCustomerAndStoresMetadata() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(mercadoPagoClient.searchCustomerIdByEmail("test@example.com")).thenReturn(Optional.empty());
        when(mercadoPagoClient.createCustomer("test@example.com")).thenReturn("cust-1");
        when(mercadoPagoClient.saveCard("cust-1", "token-1")).thenReturn(mpCard());
        when(savedCardRepository.findByUserIdAndMpCardId(1L, "card-1")).thenReturn(Optional.empty());

        SavedCardResponse response = service.saveCard(user, "token-1", "Mi Visa");

        assertThat(response.mpCardId()).isEqualTo("card-1");
        assertThat(response.alias()).isEqualTo("Mi Visa");
        assertThat(response.cardLastFour()).isEqualTo("4242");
        assertThat(response.cardBrand()).isEqualTo("visa");
        assertThat(response.paymentTypeId()).isEqualTo("credit_card");
        assertThat(user.getMpCustomerId()).isEqualTo("cust-1");
        verify(savedCardRepository).save(any(SavedCard.class));
    }

    @Test
    void listReturnsLocalSavedCards() {
        user.setMpCustomerId("cust-1");
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        when(savedCardRepository.findByUserId(1L)).thenReturn(List.of(savedCard()));

        SavedCardsResponse response = service.findAllForCurrentUser();

        assertThat(response.customerId()).isEqualTo("cust-1");
        assertThat(response.cards()).hasSize(1);
        assertThat(response.cards().get(0).cardLastFour()).isEqualTo("4242");
    }

    @Test
    void deleteRemovesCardFromMercadoPagoAndLocal() {
        user.setMpCustomerId("cust-1");
        SavedCard card = savedCard();
        when(currentUserProvider.getCurrentUser()).thenReturn(user);
        when(savedCardRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(card));

        service.deleteForCurrentUser(10L);

        verify(mercadoPagoClient).deleteCard("cust-1", "card-1");
        verify(savedCardRepository).delete(card);
    }

    private MpCard mpCard() {
        return new MpCard(
                "card-1",
                "4242",
                12,
                2030,
                new MpCard.PaymentMethod("visa", "Visa", "credit_card"),
                new MpCard.Issuer("1", "Banco")
        );
    }

    private SavedCard savedCard() {
        SavedCard card = new SavedCard();
        card.setId(10L);
        card.setUser(user);
        card.setMpCardId("card-1");
        card.setAlias("Mi Visa");
        card.setCardLastFour("4242");
        card.setCardBrand("visa");
        card.setPaymentTypeId("credit_card");
        card.setExpirationMonth(12);
        card.setExpirationYear(2030);
        return card;
    }
}
