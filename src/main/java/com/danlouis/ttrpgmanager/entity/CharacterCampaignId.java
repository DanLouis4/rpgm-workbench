package com.danlouis.ttrpgmanager.entity;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Composite primary key identifying a Character-Campaign association.
 *
 * @author Daniel Louis
 */
@Embeddable
public class CharacterCampaignId implements Serializable {

    private static final long serialVersionUID = 1L;

    // -------------------- Fields -------------------- //

    @Column(name = "character_id", nullable = false)
    private Long characterId;

    @Column(name = "campaign_id", nullable = false)
    private Long campaignId;

    // -------------------- Constructors -------------------- //

    /**
     * Constructs an empty CharacterCampaignId instance for JPA.
     */
    public CharacterCampaignId() {
    }

    /**
     * Constructs a CharacterCampaignId instance with the supplied values.
     *
     * @param characterId identifier of the Character
     * @param campaignId identifier of the Campaign
     */
    public CharacterCampaignId(Long characterId, Long campaignId) {
        this.characterId = characterId;
        this.campaignId = campaignId;
    }

    // -------------------- Getters and Setters -------------------- //

    /**
     * Returns the character id.
     *
     * @return the character id
     */
    public Long getCharacterId() {
        return characterId;
    }

    /**
     * Sets the character id.
     *
     * @param characterId identifier of the Character
     */
    public void setCharacterId(Long characterId) {
        this.characterId = characterId;
    }

    /**
     * Returns the campaign id.
     *
     * @return the campaign id
     */
    public Long getCampaignId() {
        return campaignId;
    }

    /**
     * Sets the campaign id.
     *
     * @param campaignId identifier of the Campaign
     */
    public void setCampaignId(Long campaignId) {
        this.campaignId = campaignId;
    }

    // -------------------- Equality and Hashing -------------------- //
    // For proper functioning of composite primary key in JPA, equals and hashCode must be overridden. //

    /**
     * Compares the Character and Campaign identifiers of two composite keys.
     *
     * @param obj object to compare with this key
     * @return true if both identifiers match; otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof CharacterCampaignId)) {
            return false;
        }
        CharacterCampaignId other = (CharacterCampaignId) obj;
        return Objects.equals(characterId, other.characterId)
                && Objects.equals(campaignId, other.campaignId);
    }

    /**
     * Computes the hash code from the Character and Campaign identifiers.
     *
     * @return hash code of the composite key
     */
    @Override
    public int hashCode() {
        return Objects.hash(characterId, campaignId);
    }
}
