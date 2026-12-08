package com.danlouis.ttrpgmanager.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.danlouis.ttrpgmanager.entity.ModerationCase;

/**
 * Provides persistence operations for moderation cases.
 */
public interface ModerationCaseRepository extends JpaRepository<ModerationCase, Long> {
    /**
     * Retrieves all moderation cases in reverse submission order.
     *
     * @return moderation cases, newest first
     */
    List<ModerationCase> findAllByOrderByDateSubmittedDesc();

    /**
     * Locks and retrieves upheld case identifiers for the supplied content reference. Supports
     * preserving a flag when another case is still upheld.
     *
     * @param systemId identifier of the Game System, if applicable
     * @param campaignId identifier of the Campaign
     * @param characterId identifier of the Character
     * @return identifiers of matching flagged moderation cases
     */
    @org.springframework.data.jpa.repository.Query(value = "SELECT moderation_case_id FROM moderation_cases WHERE status = 'FLAGGED' AND ((:systemId IS NOT NULL AND game_system_id = :systemId) OR (:campaignId IS NOT NULL AND campaign_id = :campaignId) OR (:characterId IS NOT NULL AND character_id = :characterId)) FOR UPDATE", nativeQuery = true)
    List<Long> findFlaggedCaseIds(@org.springframework.data.repository.query.Param("systemId") Long systemId,
            @org.springframework.data.repository.query.Param("campaignId") Long campaignId,
            @org.springframework.data.repository.query.Param("characterId") Long characterId);
}
