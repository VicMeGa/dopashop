package com.victor.demo.mapper;

import com.victor.demo.client.dto.MpCard;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.entity.SavedCard;

public class SavedCardMapper {

    private SavedCardMapper() {}

    public static SavedCardResponse toResponse(SavedCard card) {
        return new SavedCardResponse(
                card.getId(),
                card.getMpCardId(),
                card.getAlias(),
                card.getCardLastFour(),
                card.getCardBrand(),
                card.getPaymentTypeId(),
                card.getExpirationMonth(),
                card.getExpirationYear()
        );
    }

    public static SavedCard fromMpCard(SavedCard card, MpCard mpCard, String alias) {
        String lastFour = mpCard.last_four_digits() != null ? mpCard.last_four_digits() : "----";
        String brand = mpCard.payment_method() != null && mpCard.payment_method().id() != null
                ? mpCard.payment_method().id()
                : "tarjeta";
        String paymentType = mpCard.payment_method() != null
                ? mpCard.payment_method().payment_type_id()
                : null;
        String issuer = mpCard.issuer() != null ? mpCard.issuer().id() : null;

        card.setMpCardId(mpCard.id());
        card.setCardLastFour(lastFour);
        card.setCardBrand(brand);
        card.setPaymentTypeId(paymentType);
        card.setExpirationMonth(mpCard.expiration_month());
        card.setExpirationYear(mpCard.expiration_year());
        card.setIssuerId(issuer);
        if (alias != null && !alias.isBlank()) {
            card.setAlias(alias.trim());
        } else if (card.getAlias() == null || card.getAlias().isBlank()) {
            card.setAlias("Tarjeta terminada en " + lastFour);
        }
        return card;
    }
}
