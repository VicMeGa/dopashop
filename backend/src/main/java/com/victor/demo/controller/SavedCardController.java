package com.victor.demo.controller;

import com.victor.demo.dto.request.SaveCardRequest;
import com.victor.demo.dto.response.SavedCardResponse;
import com.victor.demo.dto.response.SavedCardsResponse;
import com.victor.demo.security.CurrentUserProvider;
import com.victor.demo.service.SavedCardService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment-methods")
public class SavedCardController {

    private static final Logger log = LoggerFactory.getLogger(SavedCardController.class);

    private final SavedCardService savedCardService;
    private final CurrentUserProvider currentUserProvider;

    public SavedCardController(SavedCardService savedCardService,
                               CurrentUserProvider currentUserProvider) {
        this.savedCardService = savedCardService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<SavedCardsResponse> findAll() {
        log.debug("[CONTROLLER] GET /api/payment-methods");
        return ResponseEntity.ok(savedCardService.findAllForCurrentUser());
    }

    @PostMapping
    public ResponseEntity<SavedCardResponse> save(@Valid @RequestBody SaveCardRequest request) {
        log.info("[CONTROLLER] POST /api/payment-methods");
        return ResponseEntity.ok(savedCardService.saveCard(
                currentUserProvider.getCurrentUser(),
                request.token(),
                request.alias()
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        log.info("[CONTROLLER] DELETE /api/payment-methods/{}", id);
        savedCardService.deleteForCurrentUser(id);
        return ResponseEntity.noContent().build();
    }
}
