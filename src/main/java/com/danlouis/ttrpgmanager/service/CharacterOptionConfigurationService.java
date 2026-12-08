package com.danlouis.ttrpgmanager.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.OptionGroup;
import com.danlouis.ttrpgmanager.entity.OptionValue;
import com.danlouis.ttrpgmanager.entity.SystemTerm;
import com.danlouis.ttrpgmanager.repository.OptionGroupRepository;
import com.danlouis.ttrpgmanager.repository.OptionValueRepository;
import com.danlouis.ttrpgmanager.repository.SystemTermRepository;

/**
 * Builds Game System-driven Character option configuration sections.
 * Rule legality remains the Player's responsibility; only configured
 * selectable values are presented.
 *
 * @author Daniel Louis
 */
@Service
public class CharacterOptionConfigurationService {

    private final CharacterService characterService;
    private final SystemTermRepository termRepository;
    private final OptionGroupRepository groupRepository;
    private final OptionValueRepository valueRepository;

    /**
     * Constructs a CharacterOptionConfigurationService instance with the supplied dependencies.
     *
     * @param characterService service used for character operations
     * @param termRepository repository for system term records
     * @param groupRepository repository for option group records
     * @param valueRepository repository for option value records
     */
    public CharacterOptionConfigurationService(CharacterService characterService,
            SystemTermRepository termRepository, OptionGroupRepository groupRepository,
            OptionValueRepository valueRepository) {
        this.characterService = characterService;
        this.termRepository = termRepository;
        this.groupRepository = groupRepository;
        this.valueRepository = valueRepository;
    }

    /**
     * Builds option configuration sections from the selected Character's Game System
     * terminology and option groups.
     *
     * @param characterId identifier of the Character
     * @param username username of the requesting user
     * @return option sections for the manageable Character
     */
    @Transactional(readOnly = true)
    public List<TermSection> getSections(Long characterId, String username) {
        Character character = characterService.getManageableCharacterById(characterId, username);
        List<TermSection> sections = new ArrayList<>();
        for (SystemTerm term : termRepository
                .findByGameSystemAndActiveTrueOrderByDisplayOrderAscSingularLabelAsc(character.getGameSystem())) {
            if (!term.isHasCharacterOptions()) {
                continue;
            }
            List<GroupSection> groups = new ArrayList<>();
            for (OptionGroup group : groupRepository
                    .findBySystemTermAndActiveTrueOrderByDisplayOrderAscGroupNameAsc(term)) {
                List<OptionValue> values = valueRepository
                        .findByOptionGroupAndActiveTrueOrderByDisplayOrderAscValueNameAsc(group);
                groups.add(new GroupSection(group, values));
            }
            sections.add(new TermSection(term, groups));
        }
        return sections;
    }

    /**
     * Groups configurable Character options under a Game System term.
     */
    public static final class TermSection {
        private final SystemTerm term;
        private final List<GroupSection> groups;

        /**
         * Constructs a TermSection instance with the supplied values.
         *
         * @param term the term
         * @param groups the groups
         */
        public TermSection(SystemTerm term, List<GroupSection> groups) {
            this.term = term;
            this.groups = groups;
        }

        /**
         * Returns the term.
         *
         * @return the term
         */
        public SystemTerm getTerm() {
            return term;
        }
        /**
         * Returns the groups.
         *
         * @return the resulting group section records
         */
        public List<GroupSection> getGroups() {
            return groups;
        }
    }

    /**
     * Contains an Option Group and its available values.
     */
    public static final class GroupSection {
        private final OptionGroup group;
        private final List<OptionValue> values;

        /**
         * Constructs a GroupSection instance with the supplied values.
         *
         * @param group the group
         * @param values the values
         */
        public GroupSection(OptionGroup group, List<OptionValue> values) {
            this.group = group;
            this.values = values;
        }

        /**
         * Returns the group.
         *
         * @return the group
         */
        public OptionGroup getGroup() {
            return group;
        }
        /**
         * Returns the values.
         *
         * @return the resulting option value records
         */
        public List<OptionValue> getValues() {
            return values;
        }
    }
}
