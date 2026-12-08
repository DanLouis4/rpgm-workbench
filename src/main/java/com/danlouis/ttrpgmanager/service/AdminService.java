package com.danlouis.ttrpgmanager.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.danlouis.ttrpgmanager.entity.ModerationCase.ContentType;
import com.danlouis.ttrpgmanager.repository.CampaignRepository;
import com.danlouis.ttrpgmanager.repository.CampaignSectionRepository;
import com.danlouis.ttrpgmanager.repository.CharacterOptionRepository;
import com.danlouis.ttrpgmanager.repository.CharacterProfileRepository;
import com.danlouis.ttrpgmanager.repository.CharacterRepository;
import com.danlouis.ttrpgmanager.repository.CharacterStatRepository;
import com.danlouis.ttrpgmanager.repository.GameSystemRepository;
import com.danlouis.ttrpgmanager.repository.ImageRepository;
import com.danlouis.ttrpgmanager.repository.OptionGroupRepository;
import com.danlouis.ttrpgmanager.repository.OptionValueRepository;
import com.danlouis.ttrpgmanager.repository.RoleRepository;
import com.danlouis.ttrpgmanager.repository.StatDefinitionRepository;
import com.danlouis.ttrpgmanager.repository.SystemTermRepository;
import com.danlouis.ttrpgmanager.repository.UserRepository;

/**
 * Provides read-only administrative inspection and account management.
 *
 * @author Daniel Louis
 */
@Service
public class AdminService {
    private static final Logger LOGGER = Logger.getLogger(AdminService.class.getName());
    private final ModerationCaseService moderationService;
    private final UserRepository users;
    private final RoleRepository roles;
    private final GameSystemRepository systems;
    private final CampaignRepository campaigns;
    private final CharacterRepository characters;
    private final CampaignSectionRepository sections;
    private final CharacterProfileRepository profiles;
    private final CharacterOptionRepository options;
    private final CharacterStatRepository stats;
    private final SystemTermRepository terms;
    private final OptionGroupRepository groups;
    private final OptionValueRepository values;
    private final StatDefinitionRepository definitions;
    private final ImageRepository images;

    /**
     * Constructs an AdminService instance with the supplied dependencies.
     *
     * @param moderationService service used for moderation case operations
     * @param users repository for user records
     * @param roles repository for role records
     * @param systems repository for game system records
     * @param campaigns repository for campaign records
     * @param characters repository for character records
     * @param sections repository for campaign section records
     * @param profiles repository for character profile records
     * @param options repository for character option records
     * @param stats repository for character stat records
     * @param terms repository for system term records
     * @param groups repository for option group records
     * @param values repository for option value records
     * @param definitions repository for stat definition records
     * @param images repository for image records
     */
    public AdminService(
            ModerationCaseService moderationService,
            UserRepository users,
            RoleRepository roles,
            GameSystemRepository systems,
            CampaignRepository campaigns,
            CharacterRepository characters,
            CampaignSectionRepository sections,
            CharacterProfileRepository profiles,
            CharacterOptionRepository options,
            CharacterStatRepository stats,
            SystemTermRepository terms,
            OptionGroupRepository groups,
            OptionValueRepository values,
            StatDefinitionRepository definitions,
            ImageRepository images) {
        this.moderationService = moderationService;
        this.users = users;
        this.roles = roles;
        this.systems = systems;
        this.campaigns = campaigns;
        this.characters = characters;
        this.sections = sections;
        this.profiles = profiles;
        this.options = options;
        this.stats = stats;
        this.terms = terms;
        this.groups = groups;
        this.values = values;
        this.definitions = definitions;
        this.images = images;
    }

    /**
     * Contains administrative content summary fields for the oversight list.
     */
    public record ContentRow(
            ContentType type,
            Long id,
            String name,
            String owner,
            String visibility,
            boolean flagged,
            boolean deleted,
            String imageUrl) {
        /**
         * Constructs a ContentRow instance with the supplied values.
         *
         * @param type category of the associated content
         * @param id identifier of the target record
         * @param name the name
         * @param owner the owner
         * @param visibility requested content visibility filter
         * @param flagged the administrative moderation flag
         * @param deleted the soft-deletion state
         */
        public ContentRow(
                ContentType type,
                Long id,
                String name,
                String owner,
                String visibility,
                boolean flagged,
                boolean deleted) {
            this(type, id, name, owner, visibility, flagged, deleted, null);
        }
    }

    /**
     * Contains the account status, selected role and maximum functional privilege rank
     * displayed to administrators.
     */
    public record AccountRow(Long id, String username, String role, boolean enabled, int maximumRank) {}

    /**
     * Represents a label and value in the read-only inspection view.
     */
    public record Detail(String label, String value) {}

    /**
     * Contains the content summary, artwork and descriptive fields used for administrative
     * inspection.
     */
    public record Inspection(ContentRow content, String imageUrl, List<Detail> details) {}

    // -------------------- Content Oversight -------------------- //

    /**
     * Retrieves administrative content summaries across all three content modules, including
     * private and deleted records. Applies the requested type, flag and keyword filters.
     *
     * @param username username of the requesting user
     * @param query search text used to filter records
     * @param type category of the associated content
     * @param flaggedOnly whether results must be flagged
     * @return matching content summaries ordered by name
     */
    @Transactional(readOnly = true)
    public List<ContentRow> getContent(String username, String query, ContentType type, boolean flaggedOnly) {
        moderationService.requireAdministrator(username);
        List<ContentRow> rows = new ArrayList<>();
        systems.findAll()
                .forEach(s -> rows.add(new ContentRow(
                        ContentType.GAME_SYSTEM,
                        s.getGameSystemId(),
                        s.getName(),
                        s.getOwner().getUsername(),
                        s.isPublic() ? "Public" : "Private",
                        s.isFlagged(),
                        s.isDeleted(),
                        images.findByGameSystem(s).map(i -> i.getImageUrl()).orElse(null))));
        campaigns
                .findAll()
                .forEach(c -> rows.add(new ContentRow(
                        ContentType.CAMPAIGN,
                        c.getCampaignId(),
                        c.getName(),
                        c.getOwner().getUsername(),
                        c.isPublic() ? "Public" : "Private",
                        c.isFlagged(),
                        c.isDeleted(),
                        images.findByCampaignId(c.getCampaignId())
                                .map(i -> i.getImageUrl())
                                .orElse(null))));
        characters
                .findAll()
                .forEach(c -> rows.add(new ContentRow(
                        ContentType.CHARACTER,
                        c.getCharacterId(),
                        c.getCharacterName(),
                        c.getOwner().getUsername(),
                        c.getVisibility().name(),
                        c.isFlagged(),
                        c.isDeleted(),
                        c.getImageUrl())));
        String search = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        return rows.stream()
                .filter(r -> type == null || r.type() == type)
                .filter(r -> !flaggedOnly || r.flagged())
                .filter(r ->
                        (r.name() + " " + r.owner()).toLowerCase(Locale.ROOT).contains(search))
                .sorted(java.util.Comparator.comparing(row -> row.name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Inspects a selected content record independently of ordinary visibility restrictions and
     * logs the administrative access.
     *
     * @param type category of the associated content
     * @param id identifier of the target record
     * @param username username of the requesting user
     * @return read-only inspection details and associated artwork
     * @throws ResponseStatusException if access is denied or the record is unavailable
     */
    @Transactional(readOnly = true)
    public Inspection inspect(ContentType type, Long id, String username) {
        var admin = moderationService.requireAdministrator(username);
        ContentRow row;
        String image = null;
        List<Detail> details = new ArrayList<>();
        switch (type) {
            case GAME_SYSTEM -> {
                var s = systems.findById(id).orElseThrow(AdminService::unavailable);
                row = new ContentRow(
                        type,
                        id,
                        s.getName(),
                        s.getOwner().getUsername(),
                        s.isPublic() ? "Public" : "Private",
                        s.isFlagged(),
                        s.isDeleted());
                image = images.findByGameSystem(s).map(i -> i.getImageUrl()).orElse(null);
                details.add(new Detail("Description", s.getDescription()));
                details.add(new Detail("Overview", s.getSystemOverview()));
                for (var term : terms.findByGameSystemOrderByDisplayOrderAscSingularLabelAsc(s)) {
                    details.add(new Detail("Terminology: " + term.getSingularLabel(), term.getDescription()));
                    for (var group : groups.findBySystemTermOrderByDisplayOrderAscGroupNameAsc(term)) {
                        details.add(new Detail("Option group: " + group.getGroupName(), group.getDescription()));
                        for (var value : values.findByOptionGroupOrderByDisplayOrderAscValueNameAsc(group))
                            details.add(new Detail("Option: " + value.getValueName(), value.getDescription()));
                    }
                    for (var stat : definitions.findBySystemTermOrderByDisplayOrderAscStatNameAsc(term))
                        details.add(new Detail("Statistic: " + stat.getStatName(), stat.getDescription()));
                }
            }
            case CAMPAIGN -> {
                var c = campaigns.findById(id).orElseThrow(AdminService::unavailable);
                row = new ContentRow(
                        type,
                        id,
                        c.getName(),
                        c.getOwner().getUsername(),
                        c.isPublic() ? "Public" : "Private",
                        c.isFlagged(),
                        c.isDeleted());
                image = images.findByCampaignId(id).map(i -> i.getImageUrl()).orElse(null);
                details.add(new Detail("Description", c.getDescription()));
                for (var section :
                        sections.findByCampaign_CampaignIdOrderByIsPrivateAscDisplayOrderAscCampaignSectionIdAsc(id))
                    details.add(new Detail(
                            section.getSectionTitle() + (section.isPrivate() ? " (Private)" : ""),
                            section.getContent()));
            }
            case CHARACTER -> {
                var c = characters.findById(id).orElseThrow(AdminService::unavailable);
                row = new ContentRow(
                        type,
                        id,
                        c.getCharacterName(),
                        c.getOwner().getUsername(),
                        c.getVisibility().name(),
                        c.isFlagged(),
                        c.isDeleted());
                image = c.getImageUrl();
                profiles.findByCharacter_CharacterId(id).ifPresent(p -> {
                    details.add(new Detail("Description", p.getDescription()));
                    details.add(new Detail("Special characteristics", p.getSpecialCharacteristics()));
                    details.add(new Detail("Age", p.getAge()));
                    details.add(new Detail("Gender", p.getGender()));
                    details.add(new Detail("Height", p.getHeight()));
                    details.add(new Detail("Weight", p.getWeight()));
                });
                for (var option : options.findByCharacter_CharacterIdOrderByCharacterOptionIdAsc(id))
                    details.add(new Detail("Option", option.getOptionValue().getValueName()));
                for (var stat : stats.findByCharacter_CharacterIdOrderByCharacterStatIdAsc(id))
                    details.add(new Detail(stat.getStatDefinition().getStatName(), stat.getStatValue()));
            }
            default -> throw unavailable();
        }
        LOGGER.info(() -> "Administrative inspection: user=" + admin.getUserId() + " type=" + type + " id=" + id);
        return new Inspection(row, image, List.copyOf(details));
    }

    // -------------------- Account Management -------------------- //

    /**
     * Retrieves account summaries for administrator review.
     *
     * @param username username of the requesting user
     * @return registered account summaries including their selected role and privilege ceiling
     */
    @Transactional(readOnly = true)
    public List<AccountRow> getUsers(String username) {
        moderationService.requireAdministrator(username);
        return users.findAll().stream()
                .map(u -> new AccountRow(
                        u.getUserId(),
                        u.getUsername(),
                        u.getRole().getRoleName(),
                        u.isEnabled(),
                        com.danlouis.ttrpgmanager.entity.Role.functionalRank(
                                u.getMaxRole().getRoleName())))
                .toList();
    }

    /**
     * Updates the permitted functional role ceiling and enabled status of an ordinary account.
     * Reduces the selected role if it exceeds the new ceiling.
     *
     * @param id identifier of the target record
     * @param role maximum permitted functional role
     * @param enabled whether the account is enabled
     * @param username username of the requesting user
     */
    @Transactional
    public void updateUser(Long id, String role, boolean enabled, String username) {
        var admin = moderationService.requireAdministrator(username);
        var user = users.findForPrivilegeChange(id).orElseThrow(AdminService::unavailable);
        if (admin.getUserId().equals(id)
                || "ADMINISTRATOR".equals(user.getRole().getRoleName())
                || !List.of("PLAYER", "GAME_MASTER", "GAME_DESIGNER").contains(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        var ceiling = roles.findByRoleName(role).orElseThrow(AdminService::unavailable);
        user.setMaxRole(ceiling);
        if (com.danlouis.ttrpgmanager.entity.Role.functionalRank(user.getRole().getRoleName())
                > com.danlouis.ttrpgmanager.entity.Role.functionalRank(role)) {
            user.setRole(ceiling);
        }
        user.setEnabled(enabled);
        users.save(user);
        LOGGER.info(() -> "Account update: administrator=" + admin.getUserId() + " user=" + id);
    }

    /**
     * Creates the exception used when an administrative record cannot be found.
     *
     * @return HTTP 404 exception
     */
    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Record unavailable.");
    }
}
