package com.danlouis.ttrpgmanager.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.danlouis.ttrpgmanager.entity.Campaign;
import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.GameSystem;
import com.danlouis.ttrpgmanager.repository.SearchRepository;
import com.danlouis.ttrpgmanager.search.SearchCategory;
import com.danlouis.ttrpgmanager.search.SearchQueryParser;
import com.danlouis.ttrpgmanager.search.SearchResult;

/**
 * Provides business logic for Search and Filtering.
 *
 * The service manages search criteria, record retrieval, visibility validation,
 * and filtering of existing module galleries.
 *
 * @author Daniel Louis
 */
@Service
public class SearchService {

    private final SearchRepository searchRepository;
    private final GameSystemService gameSystemService;
    private final CampaignService campaignService;
    private final CharacterService characterService;

    /**
     * Constructs the SearchService with its required repository and services.
     *
     * @param searchRepository repository used to retrieve matching records
     * @param gameSystemService service used to validate Game System ownership
     * @param campaignService service used to validate Campaign visibility
     * @param characterService service used to validate Character visibility
     */
    public SearchService(
            SearchRepository searchRepository,
            GameSystemService gameSystemService,
            CampaignService campaignService,
            CharacterService characterService) {

        this.searchRepository = searchRepository;
        this.gameSystemService = gameSystemService;
        this.campaignService = campaignService;
        this.characterService = characterService;
    }

    // -------------------- Search Retrieval -------------------- //

    /**
     * Returns matching records that the current visitor may view.
     *
     * @param category category of records to search
     * @param keyword user-entered search expression
     * @param descriptions whether descriptive content is searched
     * @param username username of the current visitor, or null for guests
     * @param advanced whether to interpret field keys and Boolean operators
     * @param filters submitted field-specific filters
     * @return matching viewable records
     */
    @Transactional(readOnly = true)
    public List<SearchResult> search(SearchCategory category, String keyword,
            boolean descriptions, String username, boolean advanced, Map<String, String> filters) {

        var groups = advanced ? SearchQueryParser.withFilters(keyword, filters) : SearchQueryParser.literal(keyword);
        if (groups.isEmpty()) {
            return List.of();
        }
        List<SearchResult> results = new ArrayList<>();

        if (category == SearchCategory.ALL || category == SearchCategory.USER) {
            for (var user : searchRepository.searchUsers(groups)) {
                // Account profiles are not yet available.
                results.add(new SearchResult("User", user.getUsername(), null));
            }
        }
        if (category == SearchCategory.ALL || category == SearchCategory.GAME_SYSTEM) {
            for (var system : searchRepository.searchGameSystems(groups, true)) {
                if (!system.isDeleted() && (gameSystemService.isOwner(system, username)
                        || (system.isPublic() && !system.isFlagged()))) {
                    results.add(new SearchResult("Game System", system.getName(),
                            "/systems/" + system.getGameSystemId(), system, null, null));
                }
            }
        }
        if (category == SearchCategory.ALL || category == SearchCategory.CAMPAIGN) {
            for (var campaign : searchRepository.searchCampaigns(groups, true)) {
                if (campaignService.canViewCampaign(campaign, username)) {
                    results.add(new SearchResult("Campaign", campaign.getName(),
                            "/campaigns/" + campaign.getCampaignId(), null, campaign, null));
                }
            }
        }
        if (category == SearchCategory.ALL || category == SearchCategory.CHARACTER) {
            for (var character : searchRepository.searchCharacters(groups, true)) {
                if (characterService.canViewCharacter(character, username)) {
                    results.add(new SearchResult("Character", character.getCharacterName(),
                            "/characters/" + character.getCharacterId(), null, null, character));
                }
            }
        }
        return List.copyOf(results);
    }

    // -------------------- Filter Options -------------------- //

    /**
     * Retrieves structured filter values from records available to the current visitor.
     *
     * @param username current visitor identity
     * @return available filter values by field
     */
    @Transactional(readOnly = true)
    public Map<String, List<String>> getSearchFilterOptions(String username) {

        List<Object> records = new ArrayList<>();
        searchRepository.searchGameSystems(List.of(), false).stream()
                .filter(system -> gameSystemService.isOwner(system, username)
                        || (system.isPublic() && !system.isFlagged()))
                .forEach(records::add);
        searchRepository.searchCampaigns(List.of(), false).stream()
                .filter(campaign -> campaignService.canViewCampaign(campaign, username))
                .forEach(records::add);
        searchRepository.searchCharacters(List.of(), false).stream()
                .filter(character -> characterService.canViewCharacter(character, username))
                .forEach(records::add);
        return getFilterOptions(records);
    }

    /**
     * Collects distinct filter values from records already eligible for a gallery.
     *
     * @param records eligible gallery records
     * @return available filter values by field
     */
    @Transactional(readOnly = true)
    public Map<String, List<String>> getFilterOptions(List<?> records) {

        Map<String, TreeSet<String>> values = new LinkedHashMap<>();
        List<Long> characterIds = new ArrayList<>();
        List<Long> systemIds = new ArrayList<>();
        List<Long> campaignIds = new ArrayList<>();
        for (Object record : records) {
            GameSystem system = null;
            if (record instanceof GameSystem gameSystem) {
                system = gameSystem;
                systemIds.add(gameSystem.getGameSystemId());
                addFilterValue(values, "name", gameSystem.getName());
                if (gameSystem.getOwner() != null) {
                    addFilterValue(values, "owner", gameSystem.getOwner().getUsername());
                }
            } else if (record instanceof Campaign campaign) {
                system = campaign.getGameSystem();
                campaignIds.add(campaign.getCampaignId());
                addFilterValue(values, "name", campaign.getName());
                if (campaign.getOwner() != null) {
                    addFilterValue(values, "owner", campaign.getOwner().getUsername());
                }
            } else if (record instanceof Character character) {
                system = character.getGameSystem();
                addFilterValue(values, "name", character.getCharacterName());
                if (character.getOwner() != null) {
                    addFilterValue(values, "owner", character.getOwner().getUsername());
                }
                characterIds.add(character.getCharacterId());
                if (character.getCharacterType() != null) {
                    addFilterValue(values, "type", character.getCharacterType().name());
                }
            }
            if (system != null) {
                addFilterValue(values, "system", system.getName());
                addFilterValue(values, "genre", system.getGenre());
                addFilterValue(values, "ruleset", system.getRulesetFamily());
                addFilterValue(values, "ruleset", system.getRulesetEdition());
            }
        }
        searchRepository.getGenderOptions(characterIds)
                .forEach(value -> addFilterValue(values, "gender", value));
        searchRepository.getRelatedFilterOptions("terminology", systemIds)
                .forEach(value -> addFilterValue(values, "terminology", value));
        searchRepository.getRelatedFilterOptions("terminology_plural", systemIds)
                .forEach(value -> addFilterValue(values, "terminology", value));
        searchRepository.getRelatedFilterOptions("group", systemIds)
                .forEach(value -> addFilterValue(values, "group", value));
        searchRepository.getRelatedFilterOptions("system_option", systemIds)
                .forEach(value -> addFilterValue(values, "option", value));
        searchRepository.getRelatedFilterOptions("character_option", characterIds)
                .forEach(value -> addFilterValue(values, "option", value));
        searchRepository.getRelatedFilterOptions("section", campaignIds)
                .forEach(value -> addFilterValue(values, "section", value));
        Map<String, List<String>> options = new LinkedHashMap<>();
        values.forEach((field, items) -> options.put(field, List.copyOf(items)));
        return options;
    }

    /**
     * Adds a non-blank filter value to its corresponding field.
     *
     * @param values collected filter values
     * @param field filter field
     * @param value available value
     */
    private void addFilterValue(Map<String, TreeSet<String>> values, String field, String value) {

        if (value != null && !value.isBlank()) {
            values.computeIfAbsent(field, key -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)).add(value);
        }
    }

    // -------------------- Module Filtering -------------------- //

    /**
     * Filters and sorts an existing gallery without expanding its access scope.
     *
     * @param <T> gallery record type
     * @param records records already available to the current visitor
     * @param category module being searched
     * @param keyword user-entered search expression
     * @param descriptions whether descriptive content is searched
     * @param sort requested display order
     * @param username current visitor identity
     * @param filters submitted field-specific filters
     * @param url function used to identify the record profile
     * @param name function used to retrieve the record name
     * @param created function used to retrieve the creation date
     * @return matching gallery records in the requested order
     */
    @Transactional(readOnly = true)
    public <T> List<T> filterGallery(List<T> records, SearchCategory category, String keyword,
            boolean descriptions, String sort, String username, Map<String, String> filters,
            Function<T, String> url, Function<T, String> name,
            Function<T, LocalDateTime> created) {

        var stream = records.stream();
        if (!SearchQueryParser.withFilters(keyword, filters).isEmpty()) {
            var matching = search(category, keyword, descriptions, username, true, filters).stream()
                    .map(result -> Objects.requireNonNull(result).url()).collect(Collectors.toSet());
            stream = stream.filter(record -> matching.contains(url.apply(record)));
        }

        var byName = Comparator.comparing(name, String.CASE_INSENSITIVE_ORDER);
        var byDate = Comparator.comparing(created,
                Comparator.nullsLast(Comparator.naturalOrder()));
        return switch (sort) {
            case "nameAsc" -> stream.sorted(byName).toList();
            case "nameDesc" -> stream.sorted(byName.reversed()).toList();
            case "oldest" -> stream.sorted(byDate).toList();
            case "newest" -> stream.sorted(byDate.reversed()).toList();
            default -> stream.toList();
        };
    }
}
