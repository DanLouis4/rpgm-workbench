package com.danlouis.ttrpgmanager.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.danlouis.ttrpgmanager.entity.CampaignMembershipStatus;
import com.danlouis.ttrpgmanager.entity.CharacterCampaign;
import com.danlouis.ttrpgmanager.entity.CharacterCampaignId;

import jakarta.persistence.LockModeType;

/**
 * Provides persistence operations for Character-Campaign associations.
 * Authorization and membership transitions are handled by the service layer.
 *
 * @author Daniel Louis
 */
public interface CharacterCampaignRepository
        extends JpaRepository<CharacterCampaign, CharacterCampaignId> {

    /**
     * Retrieves a Character's association with a specific Campaign via findById.
     *
     * @param id identifier of the target record
     * @return the matching character campaign, if present
     */
    @Override
    @EntityGraph(attributePaths = {"character", "character.owner", "character.gameSystem",
            "campaign", "campaign.owner", "campaign.gameSystem", "requestedBy"})
    Optional<CharacterCampaign> findById(CharacterCampaignId id);

    /**
     * Serialize review and withdrawal of the same pending association.
     *
     * @param id identifier of the target record
     * @return the matching character campaign, if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM CharacterCampaign m WHERE m.id = :id")
    Optional<CharacterCampaign> findForUpdate(@Param("id") CharacterCampaignId id);

    /**
     * Retrieves memberships by status; APPROVED can return at most one record.
     *
     * @param characterId identifier of the Character
     * @param membershipStatus membership status used to select associations
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"campaign", "campaign.owner", "campaign.gameSystem", "character", "character.owner", "character.gameSystem", "requestedBy"})
    List<CharacterCampaign> findByCharacter_CharacterIdAndMembershipStatus(
            Long characterId, CampaignMembershipStatus membershipStatus);

    /**
     * Checks whether a Character already has an active membership.
     *
     * @param characterId identifier of the Character
     * @param membershipStatus membership status used to select associations
     * @return true if a matching membership exists; otherwise false
     */
    boolean existsByCharacter_CharacterIdAndMembershipStatus(
            Long characterId, CampaignMembershipStatus membershipStatus);

    /**
     * Retrieves a Campaign roster when status is APPROVED.
     *
     * @param campaignId identifier of the Campaign
     * @param membershipStatus membership status used to select associations
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"character", "character.owner", "character.gameSystem"})
    List<CharacterCampaign> findByCampaign_CampaignIdAndMembershipStatusOrderByCharacter_CharacterNameAsc(
            Long campaignId, CampaignMembershipStatus membershipStatus);

    /**
     * Retrieves a Character's associations, including historical memberships.
     *
     * @param characterId identifier of the Character
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"campaign", "campaign.owner", "requestedBy"})
    List<CharacterCampaign> findByCharacter_CharacterIdOrderByRequestedAtDesc(Long characterId);

    /**
     * Retrieves memberships for a batch of Characters for dashboard card indicators.
     *
     * @param characterIds identifiers of the Characters to retrieve
     * @param membershipStatus membership status used to select associations
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"character", "campaign"})
    List<CharacterCampaign> findByCharacter_CharacterIdInAndMembershipStatus(
            Collection<Long> characterIds, CampaignMembershipStatus membershipStatus);

    /**
     * Retrieves requests received by either record owner, excluding self-initiated requests.
     *
     * @param userId identifier of the user
     * @param status requested moderation or membership status
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"character", "character.owner", "character.gameSystem",
            "campaign", "campaign.owner", "campaign.gameSystem", "requestedBy"})
    @Query("""
        SELECT m FROM CharacterCampaign m
        WHERE m.membershipStatus = :status
          AND ((m.character.owner.userId = :userId
                AND m.requestedBy.userId = m.campaign.owner.userId)
            OR (m.campaign.owner.userId = :userId
                AND m.requestedBy.userId = m.character.owner.userId))
          AND m.requestedBy.userId <> :userId
        ORDER BY m.requestedAt DESC
        """)
    List<CharacterCampaign> findIncomingRequests(@Param("userId") Long userId,
            @Param("status") CampaignMembershipStatus status);

    /**
     * Counts pending requests received by either record owner.
     *
     * @param userId identifier of the user
     * @param status requested moderation or membership status
     * @return number of incoming requests matching the supplied status
     */
    @Query("""
        SELECT COUNT(m) FROM CharacterCampaign m
        WHERE m.membershipStatus = :status
          AND ((m.character.owner.userId = :userId
                AND m.requestedBy.userId = m.campaign.owner.userId)
            OR (m.campaign.owner.userId = :userId
                AND m.requestedBy.userId = m.character.owner.userId))
          AND m.requestedBy.userId <> :userId
        """)
    long countIncomingRequests(@Param("userId") Long userId,
            @Param("status") CampaignMembershipStatus status);

    /**
     * Retrieves requests initiated by the specified user.
     *
     * @param userId identifier of the user
     * @param membershipStatus membership status used to select associations
     * @return the resulting character campaign records
     */
    @EntityGraph(attributePaths = {"character", "character.owner", "character.gameSystem",
            "campaign", "campaign.owner", "campaign.gameSystem", "requestedBy"})
    List<CharacterCampaign> findByRequestedBy_UserIdAndMembershipStatusOrderByRequestedAtDesc(
            Long userId, CampaignMembershipStatus membershipStatus);
}
