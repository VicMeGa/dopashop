package com.victor.demo.dto.response;

import java.util.List;

public record SavedCardsResponse(
        String customerId,
        List<SavedCardResponse> cards
) {}
