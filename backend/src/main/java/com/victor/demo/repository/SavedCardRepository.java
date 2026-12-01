package com.victor.demo.repository;

import com.victor.demo.entity.SavedCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavedCardRepository extends JpaRepository<SavedCard, Long> {
    List<SavedCard> findByUserId(Long userId);
    Optional<SavedCard> findByIdAndUserId(Long id, Long userId);
    Optional<SavedCard> findByUserIdAndMpCardId(Long userId, String mpCardId);
}
