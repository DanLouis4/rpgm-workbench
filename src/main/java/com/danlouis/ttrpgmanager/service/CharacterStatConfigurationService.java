package com.danlouis.ttrpgmanager.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.StatDefinition;
import com.danlouis.ttrpgmanager.entity.SystemTerm;
import com.danlouis.ttrpgmanager.repository.StatDefinitionRepository;
import com.danlouis.ttrpgmanager.repository.SystemTermRepository;

/**
 * Builds Game System-defined Character statistic configuration sections.
 * Values are recorded, not calculated or evaluated against game rules.
 *
 * @author Daniel Louis
 */
@Service
public class CharacterStatConfigurationService {

    private final CharacterService characterService;
    private final SystemTermRepository termRepository;
    private final StatDefinitionRepository definitionRepository;

    /**
     * Constructs a CharacterStatConfigurationService instance with the supplied dependencies.
     *
     * @param characterService service used for character operations
     * @param termRepository repository for system term records
     * @param definitionRepository repository for stat definition records
     */
    public CharacterStatConfigurationService(CharacterService characterService,
            SystemTermRepository termRepository, StatDefinitionRepository definitionRepository) {
        this.characterService = characterService;
        this.termRepository = termRepository;
        this.definitionRepository = definitionRepository;
    }

    /**
     * Builds statistic configuration sections from active terms and definitions in the
     * Character's Game System.
     *
     * @param characterId identifier of the Character
     * @param username username of the requesting user
     * @return statistic sections for the manageable Character
     */
    @Transactional(readOnly = true)
    public List<StatSection> getSections(Long characterId, String username) {
        Character character = characterService.getManageableCharacterById(characterId, username);
        List<StatSection> sections = new ArrayList<>();
        for (SystemTerm term : termRepository
                .findByGameSystemAndActiveTrueOrderByDisplayOrderAscSingularLabelAsc(character.getGameSystem())) {
            if (!term.isHasStats()) {
                continue;
            }
            List<StatDefinition> definitions = definitionRepository
                    .findBySystemTermAndActiveTrueOrderByDisplayOrderAscStatNameAsc(term);
            sections.add(new StatSection(term, definitions));
        }
        return sections;
    }

    /**
     * Contains statistic definitions and their presentation hierarchy for a System Term.
     */
    public static final class StatSection {
        private final SystemTerm term;
        private final List<StatDefinition> definitions;
        private final List<StatNode> roots;
        private final List<StatDisplayBlock> displayBlocks;

        /**
         * Constructs a StatSection instance with the supplied values.
         *
         * @param term the term
         * @param definitions statistic definitions in display order
         */
        public StatSection(SystemTerm term, List<StatDefinition> definitions) {
            this.term = term;
            this.definitions = definitions;
            this.roots = buildTree(definitions);
            this.displayBlocks = buildDisplayBlocks(this.roots);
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
         * Returns the definitions.
         *
         * @return the resulting stat definition records
         */
        public List<StatDefinition> getDefinitions() {
            return definitions;
        }
        /**
         * Returns the roots.
         *
         * @return the resulting stat node records
         */
        public List<StatNode> getRoots() {
            return roots;
        }
        /**
         * Returns the display blocks.
         *
         * @return the resulting stat display block records
         */
        public List<StatDisplayBlock> getDisplayBlocks() {
            return displayBlocks;
        }
    }

    /**
     * Node used only for rendering. It does not modify the JPA model.
     */
    public static final class StatNode {
        private final StatDefinition definition;
        private final List<StatNode> children = new ArrayList<>();

        /**
         * Constructs a StatNode instance with the supplied values.
         *
         * @param definition statistic definition associated with the node
         */
        public StatNode(StatDefinition definition) {
            this.definition = definition;
        }
        /**
         * Returns the definition.
         *
         * @return the definition
         */
        public StatDefinition getDefinition() {
            return definition;
        }
        /**
         * Returns the children.
         *
         * @return the resulting stat node records
         */
        public List<StatNode> getChildren() {
            return children;
        }
    }

    /**
     * Presentation-only block: a hierarchical parent, or a consecutive run
     * of independent root Stats. Keeping runs separate preserves display order.
     */
    public static final class StatDisplayBlock {
        private final List<StatNode> nodes;
        private final boolean standalone;

        /**
         * Constructs a StatDisplayBlock instance with the supplied values.
         *
         * @param nodes statistic nodes used for rendering
         * @param standalone whether the block contains independent root statistics
         */
        private StatDisplayBlock(List<StatNode> nodes, boolean standalone) {
            this.nodes = nodes;
            this.standalone = standalone;
        }

        /**
         * Returns the nodes.
         *
         * @return the resulting stat node records
         */
        public List<StatNode> getNodes() {
            return nodes;
        }
        /**
         * Indicates whether the standalone is set.
         *
         * @return true if the standalone is set; otherwise false
         */
        public boolean isStandalone() {
            return standalone;
        }
    }

    /**
     * Groups consecutive independent root statistics separately from hierarchical roots while
     * preserving display order.
     *
     * @param roots root statistic nodes in display order
     * @return ordered display blocks
     */
    private static List<StatDisplayBlock> buildDisplayBlocks(List<StatNode> roots) {
        List<StatDisplayBlock> blocks = new ArrayList<>();
        List<StatNode> standaloneRun = new ArrayList<>();
        for (StatNode node : roots) {
            if (node.getChildren().isEmpty()) {
                standaloneRun.add(node);
            } else {
                if (!standaloneRun.isEmpty()) {
                    blocks.add(new StatDisplayBlock(new ArrayList<>(standaloneRun), true));
                    standaloneRun.clear();
                }
                blocks.add(new StatDisplayBlock(List.of(node), false));
            }
        }
        if (!standaloneRun.isEmpty()) {
            blocks.add(new StatDisplayBlock(new ArrayList<>(standaloneRun), true));
        }
        return blocks;
    }

    /**
     * Preserves the repository's display order while grouping by parent Stat.
     *
     * @param definitions statistic definitions in display order
     * @return root nodes of the statistic hierarchy
     */
    private static List<StatNode> buildTree(List<StatDefinition> definitions) {
        Map<Long, StatNode> nodes = new LinkedHashMap<>();
        for (StatDefinition definition : definitions) {
            nodes.put(definition.getStatDefinitionId(), new StatNode(definition));
        }
        List<StatNode> roots = new ArrayList<>();
        for (StatDefinition definition : definitions) {
            StatNode node = nodes.get(definition.getStatDefinitionId());
            StatDefinition parent = definition.getParentStat();
            Long parentId = parent == null ? null : parent.getStatDefinitionId();
            if (parentId == null || !nodes.containsKey(parentId)
                    || parentId.equals(definition.getStatDefinitionId())
                    || createsCycle(definition, nodes)) {
                roots.add(node);
            } else {
                nodes.get(parentId).getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * Malformed parent chains must never cause recursive template rendering.
     *
     * @param definition statistic definition associated with the node
     * @param nodes statistic nodes used for rendering
     * @return true if a cycle is detected; otherwise false
     */
    private static boolean createsCycle(StatDefinition definition, Map<Long, StatNode> nodes) {
        Set<Long> visited = new HashSet<>();
        visited.add(definition.getStatDefinitionId());
        StatDefinition current = definition.getParentStat();
        while (current != null && nodes.containsKey(current.getStatDefinitionId())) {
            if (!visited.add(current.getStatDefinitionId())) return true;
            current = current.getParentStat();
        }
        return false;
    }
}
