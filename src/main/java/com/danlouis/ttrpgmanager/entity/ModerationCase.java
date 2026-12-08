package com.danlouis.ttrpgmanager.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Represents a content moderation case within RPGM Workbench.
 *
 * <p>A moderation case may originate from a user-submitted
 * report or an administrator-initiated investigation.</p>
 *
 * <p>Each case references one Game System, Campaign, or
 * Character at the time of submission. Historical content
 * information is retained if the referenced record is
 * permanently deleted.</p>
 *
 * @author Daniel Louis
 */
@Entity
@Table(name = "moderation_cases")
public class ModerationCase {

    // -------------------- Enumerations -------------------- //

    /**
     * Identifies the type of content associated with
     * a moderation case.
     */
    public enum ContentType {

        GAME_SYSTEM("Game System"),
        CAMPAIGN("Campaign"),
        CHARACTER("Character");

        /**
         * The user-facing label.
         */
        private final String displayName;

        /**
         * Constructs a ContentType instance with the supplied values.
         *
         * @param displayName user-facing label
         */
        ContentType(String displayName) {
            this.displayName = displayName;
        }

        /**
         * Returns the user-facing label.
         *
         * @return the user-facing label
         */
        public String getDisplayName() {
            return displayName;
        }
    }


    /**
     * Identifies the origin of a moderation case.
     */
    public enum Source {

        USER_REPORT("User Report"),
        ADMIN_INITIATED("Administrator Initiated");

        /**
         * The user-facing label.
         */
        private final String displayName;

        /**
         * Constructs a Source instance with the supplied values.
         *
         * @param displayName user-facing label
         */
        Source(String displayName) {
            this.displayName = displayName;
        }

        /**
         * Returns the user-facing label.
         *
         * @return the user-facing label
         */
        public String getDisplayName() {
            return displayName;
        }
    }


    /**
     * Identifies the reason for initiating a moderation case.
     */
    public enum Reason {

        INAPPROPRIATE_CONTENT("Inappropriate Content"),
        ILLEGAL_CONTENT("Illegal Content"),
        COPYRIGHT_VIOLATION("Copyright or IP Violation"),
        HARASSMENT("Harassment or Abusive Content"),
        DISCRIMINATION("Hateful or Discriminatory Content"),
        SPAM("Spam or Advertising"),
        FRAUD("Fraudulent Content"),
        OTHER("Other");

        /**
         * The user-facing label.
         */
        private final String displayName;

        /**
         * Constructs a Reason instance with the supplied values.
         *
         * @param displayName user-facing label
         */
        Reason(String displayName) {
            this.displayName = displayName;
        }

        /**
         * Returns the user-facing label.
         *
         * @return the user-facing label
         */
        public String getDisplayName() {
            return displayName;
        }
    }


    /**
     * Represents the current review status of a moderation case.
     */
    public enum Status {

        PENDING("Not Yet Reviewed"),
        UNDER_REVIEW("Under Review"),
        FLAGGED("Flagged"),
        CLEARED("Cleared");

        /**
         * The user-facing label.
         */
        private final String displayName;

        /**
         * Constructs a Status instance with the supplied values.
         *
         * @param displayName user-facing label
         */
        Status(String displayName) {
            this.displayName = displayName;
        }

        /**
         * Returns the user-facing label.
         *
         * @return the user-facing label
         */
        public String getDisplayName() {
            return displayName;
        }
    }


    // -------------------- Fields -------------------- //

    /**
     * Database-generated moderation case identifier.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "moderation_case_id", nullable = false, updatable = false)
    private Long moderationCaseId;

    /**
     * Associated Game System, if applicable.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_system_id")
    private GameSystem gameSystem;

    /**
     * Associated Campaign, if applicable.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id")
    private Campaign campaign;

    /**
     * Associated Character, if applicable.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private Character character;

    /**
     * Historical content type at the time of submission.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, updatable = false)
    private ContentType contentType;

    /**
     * Historical name of the reported content.
     */
    @Column(name = "content_name", nullable = false, updatable = false, length = 255)
    private String contentName;

    /**
     * Historical identifier of the content owner.
     */
    @Column(name = "content_owner_user_id", nullable = false, updatable = false)
    private Long contentOwnerUserId;

    /**
     * User or administrator who initiated the case.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by_user_id", nullable = false, updatable = false)
    private User submittedBy;

    /**
     * Origin of the moderation case.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, updatable = false)
    private Source source = Source.USER_REPORT;

    /**
     * Reason for initiating the moderation case.
     */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "reason", nullable = false, length = 50)
    private Reason reason;

    /**
     * Additional information provided by the submitter.
     */
    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    /**
     * Current administrative review status.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status = Status.PENDING;

    /**
     * Administrator responsible for reviewing the case.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewer_user_id")
    private User reviewer;

    /**
     * Comments recorded during administrative review.
     */
    @Column(name = "reviewer_comment", columnDefinition = "TEXT")
    private String reviewerComment;

    /**
     * Date and time the case was submitted.
     */
    @CreationTimestamp
    @Column(name = "date_submitted", nullable = false, updatable = false)
    private LocalDateTime dateSubmitted;

    /**
     * Date and time the moderation decision was recorded.
     */
    @Column(name = "date_reviewed")
    private LocalDateTime dateReviewed;


    // -------------------- Constructors -------------------- //

    /**
     * Constructs an empty ModerationCase instance for JPA.
     */
    public ModerationCase() {
    }


    /**
     * Constructs a moderation case with its content reference,
     * historical information, and submission details.
     *
     * @param gameSystem associated Game System, if applicable
     * @param campaign associated Campaign, if applicable
     * @param character associated Character, if applicable
     * @param contentType type of associated content
     * @param contentName historical name of the content
     * @param contentOwnerUserId identifier of the content owner
     * @param submittedBy user who initiated the case
     * @param source origin of the moderation case
     * @param reason reason for initiating the case
     * @param comment additional submission information
     */
    public ModerationCase(
            GameSystem gameSystem,
            Campaign campaign,
            Character character,
            ContentType contentType,
            String contentName,
            Long contentOwnerUserId,
            User submittedBy,
            Source source,
            Reason reason,
            String comment) {

        this.gameSystem = gameSystem;
        this.campaign = campaign;
        this.character = character;
        this.contentType = contentType;
        this.contentName = contentName;
        this.contentOwnerUserId = contentOwnerUserId;
        this.submittedBy = submittedBy;
        this.source = source;
        this.reason = reason;
        this.comment = comment;
        this.status = Status.PENDING;
    }


    // -------------------- Getters and Setters -------------------- //

    /**
     * Returns the moderation case id.
     *
     * @return the moderation case id
     */
    public Long getModerationCaseId() {
        return moderationCaseId;
    }

    /**
     * Sets the moderation case id.
     *
     * @param moderationCaseId identifier of the moderation case
     */
    public void setModerationCaseId(Long moderationCaseId) {
        this.moderationCaseId = moderationCaseId;
    }


    /**
     * Returns the game system.
     *
     * @return the game system
     */
    public GameSystem getGameSystem() {
        return gameSystem;
    }

    /**
     * Sets the game system.
     *
     * @param gameSystem the game system
     */
    public void setGameSystem(GameSystem gameSystem) {
        this.gameSystem = gameSystem;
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
     * Sets the campaign.
     *
     * @param campaign the campaign
     */
    public void setCampaign(Campaign campaign) {
        this.campaign = campaign;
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
     * Sets the character.
     *
     * @param character the character
     */
    public void setCharacter(Character character) {
        this.character = character;
    }


    /**
     * Returns the category of the reported content.
     *
     * @return the category of the reported content
     */
    public ContentType getContentType() {
        return contentType;
    }

    /**
     * Sets the category of the reported content.
     *
     * @param contentType category of the associated content
     */
    public void setContentType(ContentType contentType) {
        this.contentType = contentType;
    }


    /**
     * Returns the historical name of the reported content.
     *
     * @return the historical name of the reported content
     */
    public String getContentName() {
        return contentName;
    }

    /**
     * Sets the historical name of the reported content.
     *
     * @param contentName historical name of the content
     */
    public void setContentName(String contentName) {
        this.contentName = contentName;
    }


    /**
     * Returns the historical identifier of the content owner.
     *
     * @return the historical identifier of the content owner
     */
    public Long getContentOwnerUserId() {
        return contentOwnerUserId;
    }

    /**
     * Sets the historical identifier of the content owner.
     *
     * @param contentOwnerUserId historical identifier of the content owner
     */
    public void setContentOwnerUserId(Long contentOwnerUserId) {
        this.contentOwnerUserId = contentOwnerUserId;
    }


    /**
     * Returns the user who initiated the moderation case.
     *
     * @return the user who initiated the moderation case
     */
    public User getSubmittedBy() {
        return submittedBy;
    }

    /**
     * Sets the user who initiated the moderation case.
     *
     * @param submittedBy user initiating the moderation case
     */
    public void setSubmittedBy(User submittedBy) {
        this.submittedBy = submittedBy;
    }


    /**
     * Returns the origin of the moderation case.
     *
     * @return the origin of the moderation case
     */
    public Source getSource() {
        return source;
    }

    /**
     * Sets the origin of the moderation case.
     *
     * @param source origin of the request or case
     */
    public void setSource(Source source) {
        this.source = source;
    }


    /**
     * Returns the reason for the moderation case.
     *
     * @return the reason for the moderation case
     */
    public Reason getReason() {
        return reason;
    }

    /**
     * Sets the reason for the moderation case.
     *
     * @param reason reason selected for the moderation case
     */
    public void setReason(Reason reason) {
        this.reason = reason;
    }


    /**
     * Returns the additional submission comments.
     *
     * @return the additional submission comments
     */
    public String getComment() {
        return comment;
    }

    /**
     * Sets the additional submission comments.
     *
     * @param comment additional comments supplied for the operation
     */
    public void setComment(String comment) {
        this.comment = comment;
    }


    /**
     * Returns the current moderation status.
     *
     * @return the current moderation status
     */
    public Status getStatus() {
        return status;
    }

    /**
     * Sets the current moderation status.
     *
     * @param status requested moderation or membership status
     */
    public void setStatus(Status status) {
        this.status = status;
    }


    /**
     * Returns the administrator assigned to the review.
     *
     * @return the administrator assigned to the review
     */
    public User getReviewer() {
        return reviewer;
    }

    /**
     * Sets the administrator assigned to the review.
     *
     * @param reviewer administrator reviewing the case
     */
    public void setReviewer(User reviewer) {
        this.reviewer = reviewer;
    }


    /**
     * Returns the comments recorded during administrative review.
     *
     * @return the comments recorded during administrative review
     */
    public String getReviewerComment() {
        return reviewerComment;
    }

    /**
     * Sets the comments recorded during administrative review.
     *
     * @param reviewerComment comments recorded by the reviewing administrator
     */
    public void setReviewerComment(String reviewerComment) {
        this.reviewerComment = reviewerComment;
    }


    /**
     * Returns the case submission timestamp.
     *
     * @return the case submission timestamp
     */
    public LocalDateTime getDateSubmitted() {
        return dateSubmitted;
    }

    /**
     * Sets the case submission timestamp.
     *
     * @param dateSubmitted submission timestamp
     */
    public void setDateSubmitted(LocalDateTime dateSubmitted) {
        this.dateSubmitted = dateSubmitted;
    }


    /**
     * Returns the administrative review timestamp.
     *
     * @return the administrative review timestamp
     */
    public LocalDateTime getDateReviewed() {
        return dateReviewed;
    }

    /**
     * Sets the administrative review timestamp.
     *
     * @param dateReviewed review decision timestamp
     */
    public void setDateReviewed(LocalDateTime dateReviewed) {
        this.dateReviewed = dateReviewed;
    }
}