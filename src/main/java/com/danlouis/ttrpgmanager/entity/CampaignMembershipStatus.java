package com.danlouis.ttrpgmanager.entity;

/**
 * Represents the membership status of a Character associated with a Campaign.
 *
 * @author Daniel Louis
 */
public enum CampaignMembershipStatus {
    /**
     * A membership request awaiting approval.
     */
    PENDING,
    /**
     * An approved and active Campaign membership.
     */
    APPROVED,
    /**
     * A membership request declined by its recipient.
     */
    REJECTED,
    /**
     * A previously approved membership that has ended.
     */
    INACTIVE
}
