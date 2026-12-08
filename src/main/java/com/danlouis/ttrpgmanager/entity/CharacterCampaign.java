package com.danlouis.ttrpgmanager.entity;

import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Represents a membership request or association between a Character and Campaign.
 * Compatibility, authorization, and status transitions are validated by the service layer.
 * The database-generated active_character_id enforces single active membership.
 *
 * @author Daniel Louis
 */
@Entity
@Table(name = "character_campaigns")
public class CharacterCampaign {

    // -------------------- Fields -------------------- //

    /**
     * The record identifier.
     */
    @EmbeddedId
    private CharacterCampaignId id;

    @MapsId("characterId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "character_id", nullable = false)
    private Character character;

    @MapsId("campaignId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_user_id", nullable = false)
    private User requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_status", nullable = false)
    private CampaignMembershipStatus membershipStatus = CampaignMembershipStatus.PENDING;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    // -------------------- Constructors -------------------- //

    /**
     * Constructs an empty CharacterCampaign instance for JPA.
     */
    public CharacterCampaign() {
    }

    /**
     * Constructs a pending request between existing records.
     *
     * @param character the character
     * @param campaign the campaign
     * @param requestedBy user who initiated the membership request
     */
    public CharacterCampaign(Character character, Campaign campaign, User requestedBy) {
        this.character = Objects.requireNonNull(character);
        this.campaign = Objects.requireNonNull(campaign);
        this.requestedBy = Objects.requireNonNull(requestedBy);
        this.id = new CharacterCampaignId(
                Objects.requireNonNull(character.getCharacterId()),
                Objects.requireNonNull(campaign.getCampaignId()));
        this.requestedAt = LocalDateTime.now();
    }

    /**
     * Initializes the request timestamp before persistence if no timestamp has been assigned.
     */
    @PrePersist
    private void initializeRequestedAt() {
        if (requestedAt == null) {
            requestedAt = LocalDateTime.now();
        }
    }

    // -------------------- Getters and Setters -------------------- //

    /**
     * Returns the record identifier.
     *
     * @return the record identifier
     */
    public CharacterCampaignId getId() {
        return id;
    }

    /**
     * Returns the character.
     *
     * @return the character
     */
    public Character getCharacter() {
        return character;
    }

    /**
     * Returns the campaign.
     *
     * @return the campaign
     */
    public Campaign getCampaign() {
        return campaign;
    }

    /**
     * Returns the user who initiated the membership request.
     *
     * @return the user who initiated the membership request
     */
    public User getRequestedBy() {
        return requestedBy;
    }

    /**
     * Sets the user who initiated the membership request.
     *
     * @param requestedBy user who initiated the membership request
     */
    public void setRequestedBy(User requestedBy) {
        this.requestedBy = Objects.requireNonNull(requestedBy);
    }

    /**
     * Returns the current membership status.
     *
     * @return the current membership status
     */
    public CampaignMembershipStatus getMembershipStatus() {
        return membershipStatus;
    }

    /**
     * Sets the current membership status.
     *
     * @param membershipStatus membership status used to select associations
     */
    public void setMembershipStatus(CampaignMembershipStatus membershipStatus) {
        this.membershipStatus = Objects.requireNonNull(membershipStatus);
    }

    /**
     * Returns the membership request timestamp.
     *
     * @return the membership request timestamp
     */
    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    /**
     * Sets the membership request timestamp.
     *
     * @param requestedAt membership request timestamp
     */
    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = Objects.requireNonNull(requestedAt);
    }

    /**
     * Returns the membership review timestamp.
     *
     * @return the membership review timestamp
     */
    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    /**
     * Sets the membership review timestamp.
     *
     * @param reviewedAt membership review timestamp
     */
    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }
}
