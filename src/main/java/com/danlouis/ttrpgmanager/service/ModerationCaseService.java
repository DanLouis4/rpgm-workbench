package com.danlouis.ttrpgmanager.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.danlouis.ttrpgmanager.entity.ModerationCase;
import com.danlouis.ttrpgmanager.entity.ModerationCase.ContentType;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Reason;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Source;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Status;
import com.danlouis.ttrpgmanager.entity.User;
import com.danlouis.ttrpgmanager.repository.CampaignRepository;
import com.danlouis.ttrpgmanager.repository.CharacterRepository;
import com.danlouis.ttrpgmanager.repository.GameSystemRepository;
import com.danlouis.ttrpgmanager.repository.ModerationCaseRepository;
import com.danlouis.ttrpgmanager.repository.UserRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/**
 * Manages submission, review and resolution of content moderation cases.
 * Ownership is never transferred by a moderation decision.
 *
 * @author Daniel Louis
 */
@Service
public class ModerationCaseService {

    private static final Logger LOGGER = Logger.getLogger(ModerationCaseService.class.getName());
    private final ModerationCaseRepository caseRepository;
    private final UserRepository userRepository;
    private final GameSystemRepository gameSystemRepository;
    private final CampaignRepository campaignRepository;
    private final CharacterRepository characterRepository;
    private final CampaignService campaignService;
    private final CharacterService characterService;
    private final EntityManager entityManager;

    /**
     * Constructs a ModerationCaseService instance with the supplied dependencies.
     *
     * @param caseRepository repository for moderation case records
     * @param userRepository repository for user records
     * @param gameSystemRepository repository for game system records
     * @param campaignRepository repository for campaign records
     * @param characterRepository repository for character records
     * @param campaignService service used for campaign operations
     * @param characterService service used for character operations
     * @param entityManager entity manager used for persistence and locking
     */
    public ModerationCaseService(ModerationCaseRepository caseRepository,
            UserRepository userRepository, GameSystemRepository gameSystemRepository,
            CampaignRepository campaignRepository, CharacterRepository characterRepository,
            CampaignService campaignService, CharacterService characterService,
            EntityManager entityManager) {
        this.caseRepository = caseRepository;
        this.userRepository = userRepository;
        this.gameSystemRepository = gameSystemRepository;
        this.campaignRepository = campaignRepository;
        this.characterRepository = characterRepository;
        this.campaignService = campaignService;
        this.characterService = characterService;
        this.entityManager = entityManager;
    }

    // -------------------- Authorization -------------------- //
    /**
     * Retrieves an enabled user for a protected moderation operation.
     *
     * @param username username of the requesting user
     * @return the enabled user
     * @throws ResponseStatusException if the account is not authorized
     */
    public User requireUser(String username) {
        return userRepository.findByUsername(username).filter(user -> user.isEnabled())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    /**
     * Requires an enabled account with the Administrator role.
     *
     * @param username username of the requesting user
     * @return the authorized administrator
     * @throws ResponseStatusException if the account is not authorized
     */
    public User requireAdministrator(String username) {
        User user = requireUser(username);
        if (!"ADMINISTRATOR".equals(user.getRole().getRoleName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return user;
    }

    // -------------------- Case Submission -------------------- //

    /**
     * Creates a moderation case for exactly one existing content record. Ordinary reports
     * require access to the record and cannot target the submitter's own content;
     * administrator-initiated cases require administrative authorization. Historical content
     * details are obtained from the record.
     *
     * @param type category of the associated content
     * @param id identifier of the target record
     * @param reason reason selected for the moderation case
     * @param comment additional comments supplied for the operation
     * @param username username of the requesting user
     * @param administrative whether the case is initiated by an administrator
     * @throws IllegalArgumentException if the reason or report submission is invalid
     * @throws ResponseStatusException if the account or content is unavailable
     */
    @Transactional
    public void submit(ContentType type, Long id, Reason reason, String comment,
            String username, boolean administrative) {
        User user = administrative ? requireAdministrator(username) : requireUser(username);
        if (reason == null || (reason == Reason.OTHER && (comment == null || comment.isBlank()))
                || (comment != null && comment.length() > 4000)) {
            throw new IllegalArgumentException("Select a reason and provide a comment for Other (maximum 4000 characters).");
        }
        ModerationCase entry = new ModerationCase();
        entry.setContentType(type);
        entry.setSubmittedBy(user);
        entry.setSource(administrative ? Source.ADMIN_INITIATED : Source.USER_REPORT);
        entry.setReason(reason);
        entry.setComment(comment);
        User owner;
        switch (type) {
            case GAME_SYSTEM -> {
                var record = gameSystemRepository.findById(id).orElseThrow(ModerationCaseService::unavailable);
                owner = record.getOwner();
                if (!administrative && (record.isDeleted() || record.isFlagged() || !record.isPublic())) throw unavailable();
                entry.setGameSystem(record);
                entry.setContentName(record.getName());
            }
            case CAMPAIGN -> {
                var record = campaignRepository.findById(id).orElseThrow(ModerationCaseService::unavailable);
                owner = record.getOwner();
                if (!administrative && !campaignService.canViewCampaign(record, username)) throw unavailable();
                entry.setCampaign(record);
                entry.setContentName(record.getName());
            }
            case CHARACTER -> {
                var record = characterRepository.findById(id).orElseThrow(ModerationCaseService::unavailable);
                owner = record.getOwner();
                if (!administrative && !characterService.canViewCharacter(record, username)) throw unavailable();
                entry.setCharacter(record);
                entry.setContentName(record.getCharacterName());
            }
            default -> throw unavailable();
        }
        if (!administrative && Objects.equals(owner.getUserId(), user.getUserId())) {
            throw new IllegalArgumentException("You cannot report your own content.");
        }
        entry.setContentOwnerUserId(owner.getUserId());
        caseRepository.save(entry);
    }

    // -------------------- Case Review -------------------- //

    /**
     * Retrieves moderation cases after verifying administrator access.
     *
     * @param username username of the requesting user
     * @return moderation cases ordered by submission date, newest first
     */
    @Transactional(readOnly = true)
    public List<ModerationCase> getCases(String username) {
        requireAdministrator(username);
        return caseRepository.findAllByOrderByDateSubmittedDesc();
    }

    /**
     * Reviews a pending case or resolves a previously reviewed case.
     * Updates the record flag according to all upheld cases for that content.
     *
     * @param id identifier of the target record
     * @param status requested moderation or membership status
     * @param comment additional comments supplied for the operation
     * @param username username of the requesting user
     */
    @Transactional
    public void review(Long id, Status status, String comment, String username) {
        User reviewer = requireAdministrator(username);
        ModerationCase entry = entityManager.find(ModerationCase.class, id);
        if (entry == null) throw unavailable();
        if (status == Status.PENDING || status == null || comment == null || comment.length() > 4000
                || ((status == Status.FLAGGED || status == Status.CLEARED) && comment.isBlank())) {
            throw new IllegalArgumentException("A decision requires a reviewer comment (maximum 4000 characters).");
        }
        if (status == Status.UNDER_REVIEW && entry.getStatus() != Status.PENDING) {
            throw new IllegalArgumentException("Only pending cases can enter review.");
        }
        Object content = switch (entry.getContentType()) {
            case GAME_SYSTEM -> entry.getGameSystem();
            case CAMPAIGN -> entry.getCampaign();
            case CHARACTER -> entry.getCharacter();
        };
        if (status == Status.FLAGGED && content == null) {
            throw new IllegalArgumentException("Purged content cannot be flagged. Clear the case with an explanation.");
        }
        if (content != null) entityManager.lock(content, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(entry, LockModeType.PESSIMISTIC_WRITE);
        if (status == Status.UNDER_REVIEW && entry.getStatus() != Status.PENDING)
            throw new IllegalArgumentException("Only pending cases can enter review.");
        Status previous = entry.getStatus();
        entry.setStatus(status);
        entry.setReviewer(reviewer);
        entry.setReviewerComment(comment);
        entry.setDateReviewed(status == Status.UNDER_REVIEW ? null : LocalDateTime.now());
        caseRepository.saveAndFlush(entry);
        if (content != null && (status == Status.FLAGGED || (previous == Status.FLAGGED && status == Status.CLEARED))) {
            // Serialize decisions for the same content and retain flags upheld by other cases.
            boolean flagged = !caseRepository.findFlaggedCaseIds(
                    entry.getGameSystem() == null ? null : entry.getGameSystem().getGameSystemId(),
                    entry.getCampaign() == null ? null : entry.getCampaign().getCampaignId(),
                    entry.getCharacter() == null ? null : entry.getCharacter().getCharacterId()).isEmpty();
            if (content instanceof com.danlouis.ttrpgmanager.entity.GameSystem system) system.setFlagged(flagged);
            if (content instanceof com.danlouis.ttrpgmanager.entity.Campaign campaign) campaign.setFlagged(flagged);
            if (content instanceof com.danlouis.ttrpgmanager.entity.Character character) character.setFlagged(flagged);
        }
        LOGGER.info(() -> "Moderation case " + id + " reviewed by user " + reviewer.getUserId() + ": " + status);
    }

    /**
     * Creates the exception used when content cannot be accessed for moderation.
     *
     * @return HTTP 404 exception
     */
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Content unavailable.");
    }
}
