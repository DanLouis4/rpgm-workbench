package com.danlouis.ttrpgmanager.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.danlouis.ttrpgmanager.entity.Campaign;
import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.GameSystem;
import com.danlouis.ttrpgmanager.entity.User;
import com.danlouis.ttrpgmanager.search.SearchQueryParser.SearchTerm;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * Builds parameterized global search queries using application-defined fields.
 * Related records use EXISTS so negative terms exclude the whole record and
 * multiple matching child records do not duplicate results.
 *
 * @author Daniel Louis
 */
@Repository
public class SearchRepository {

    private final EntityManager entityManager;

    /**
     * Constructs the SearchRepository with its persistence context.
     *
     * @param entityManager manager used to execute parameterized queries
     */
    public SearchRepository(EntityManager entityManager) {

        this.entityManager = entityManager;
    }

    // -------------------- Search Retrieval -------------------- //

    /**
     * Retrieves enabled users matching the specified criteria.
     *
     * @param groups parsed search conditions
     * @return matching enabled users
     */
    public List<User> searchUsers(List<List<SearchTerm>> groups) {

        return search(User.class, "User", "r.enabled = true", "r.username", groups, false,
                List.of(field("user", "r.username"), field("name", "r.username")));
    }

    /**
     * Retrieves Game Systems matching the specified criteria.
     *
     * @param groups parsed search conditions
     * @param descriptions whether to include descriptive content in general searches
     * @return matching non-deleted Game Systems
     */
    public List<GameSystem> searchGameSystems(List<List<SearchTerm>> groups, boolean descriptions) {

        return search(GameSystem.class, "GameSystem", "r.isDeleted = false", "r.name", groups, descriptions,
                List.of(field("name", "r.name"), field("genre", "r.genre"),
                        field("ruleset", "r.rulesetFamily"), field("ruleset", "r.rulesetEdition"),
                        descriptive("description", "r.description"), descriptive("overview", "r.systemOverview"),
                        field("owner", "r.owner.username"), field("user", "r.owner.username"),
                        relation("terminology", false, "SystemTerm t", "t.gameSystem = r and t.active = true", "t.singularLabel", "t.pluralLabel"),
                        relation("group", false, "OptionGroup g", "g.systemTerm.gameSystem = r and g.active = true and g.systemTerm.active = true", "g.groupName"),
                        relation("option", false, "OptionValue v", "v.optionGroup.systemTerm.gameSystem = r and v.active = true and v.optionGroup.active = true and v.optionGroup.systemTerm.active = true", "v.valueName")));
    }

    /**
     * Retrieves Campaigns matching the specified criteria.
     *
     * @param groups parsed search conditions
     * @param descriptions whether to include descriptive content in general searches
     * @return matching non-deleted Campaigns
     */
    public List<Campaign> searchCampaigns(List<List<SearchTerm>> groups, boolean descriptions) {

        return search(Campaign.class, "Campaign", "r.isDeleted = false", "r.name", groups, descriptions,
                List.of(field("name", "r.name"), field("system", "r.gameSystem.name"),
                        field("genre", "r.gameSystem.genre"), field("ruleset", "r.gameSystem.rulesetFamily"),
                        field("ruleset", "r.gameSystem.rulesetEdition"), field("owner", "r.owner.username"),
                        field("user", "r.owner.username"), descriptive("description", "r.description"),
                        relation("section", false, "CampaignSection s", "s.campaign = r and s.isPrivate = false", "s.sectionTitle"),
                        relation("section", true, "CampaignSection s", "s.campaign = r and s.isPrivate = false", "s.content")));
    }

    /**
     * Retrieves Characters matching the specified criteria.
     *
     * @param groups parsed search conditions
     * @param descriptions whether to include descriptive content in general searches
     * @return matching non-deleted Characters
     */
    public List<Character> searchCharacters(List<List<SearchTerm>> groups, boolean descriptions) {

        return search(Character.class, "Character", "r.deleted = false", "r.characterName", groups, descriptions,
                List.of(field("name", "r.characterName"), field("system", "r.gameSystem.name"),
                        field("genre", "r.gameSystem.genre"), field("ruleset", "r.gameSystem.rulesetFamily"),
                        field("ruleset", "r.gameSystem.rulesetEdition"), field("owner", "r.owner.username"),
                        field("user", "r.owner.username"), field("type", "r.characterType"),
                        relation("gender", false, "CharacterProfile p", "p.character = r", "p.gender"),
                        relation("special_characteristics", false, "CharacterProfile p", "p.character = r", "p.specialCharacteristics"),
                        relation("description", true, "CharacterProfile p", "p.character = r", "p.description"),
                        relation("option", false, "CharacterOption o", "o.character = r and o.optionValue.active = true and o.optionValue.optionGroup.active = true and o.optionValue.optionGroup.systemTerm.active = true", "o.optionValue.valueName")));
    }

    /**
     * Retrieves distinct gender values for eligible Character records.
     *
     * @param characterIds identifiers of Characters already authorized for display
     * @return available gender values
     */
    public List<String> getGenderOptions(List<Long> characterIds) {

        if (characterIds.isEmpty()) {
            return List.of();
        }
        return entityManager.createQuery("select distinct p.gender from CharacterProfile p "
                + "where p.character.characterId in :ids and p.gender is not null", String.class)
                .setParameter("ids", characterIds).getResultList();
    }

    /**
     * Retrieves distinct related filter values for previously authorized records.
     *
     * @param field allowlisted suggestion field
     * @param ids identifiers of eligible parent records
     * @return available filter values
     */
    public List<String> getRelatedFilterOptions(String field, List<Long> ids) {

        if (ids.isEmpty()) {
            return List.of();
        }
        String jpql = switch (field) {
            case "terminology" -> "select distinct t.singularLabel from SystemTerm t where t.gameSystem.gameSystemId in :ids and t.active = true";
            case "terminology_plural" -> "select distinct t.pluralLabel from SystemTerm t where t.gameSystem.gameSystemId in :ids and t.active = true";
            case "group" -> "select distinct g.groupName from OptionGroup g where g.systemTerm.gameSystem.gameSystemId in :ids and g.active = true and g.systemTerm.active = true";
            case "system_option" -> "select distinct v.valueName from OptionValue v where v.optionGroup.systemTerm.gameSystem.gameSystemId in :ids and v.active = true and v.optionGroup.active = true and v.optionGroup.systemTerm.active = true";
            case "character_option" -> "select distinct o.optionValue.valueName from CharacterOption o where o.character.characterId in :ids and o.optionValue.active = true and o.optionValue.optionGroup.active = true and o.optionValue.optionGroup.systemTerm.active = true";
            case "section" -> "select distinct s.sectionTitle from CampaignSection s where s.campaign.campaignId in :ids and s.isPrivate = false";
            default -> throw new IllegalArgumentException("Unsupported suggestion field.");
        };
        return entityManager.createQuery(jpql, String.class)
                .setParameter("ids", ids).getResultList();
    }

    // -------------------- Query Construction -------------------- //

    /**
     * Describes an internal searchable field and its query expression.
     */
    private record SearchField(String key, boolean descriptive, String expression) {
    }

    /**
     * Defines a searchable field using a direct entity property path.
     *
     * @param key search field key
     * @param path entity property path
     * @return search field definition
     */
    private static SearchField field(String key, String path) {

        return new SearchField(key, false, match(path, "@comparison@"));
    }

    /**
     * Defines a descriptive field included when description searching is enabled.
     *
     * @param key search field key
     * @param path entity property path
     * @return descriptive search field definition
     */
    private static SearchField descriptive(String key, String path) {

        return new SearchField(key, true, match(path, "@comparison@"));
    }

    /**
     * Defines a searchable field backed by a related-record expression.
     *
     * @param key search field key
     * @param descriptive whether the field is descriptive
     * @param from related-record query source
     * @param relationship relationship predicate connecting the records
     * @param fields related fields included in the comparison
     * @return related search field definition
     */
    private static SearchField relation(String key, boolean descriptive, String from,
            String relationship, String... fields) {

        return new SearchField(key, descriptive, related(from, relationship, List.of(fields)));
    }

    /**
     * Executes a query constructed exclusively from application-defined JPQL fragments.
     *
     * @param <T> entity type returned by the query
     * @param type entity class
     * @param entity application-defined entity name
     * @param available baseline record eligibility predicate
     * @param order application-defined sort expression
     * @param groups parsed search conditions
     * @param descriptions whether descriptive fields participate in general searches
     * @param fields allowlisted searchable expressions
     * @return matching records
     */
    private <T> List<T> search(Class<T> type, String entity, String available, String order,
            List<List<SearchTerm>> groups, boolean descriptions, List<SearchField> fields) {
        List<String> alternatives = new ArrayList<>();
        List<String> parameters = new ArrayList<>();
        for (List<SearchTerm> group : groups) {
            List<String> conditions = new ArrayList<>();
            for (SearchTerm term : group) {
                List<String> matches = new ArrayList<>();
                for (String value : term.choices()) {
                    String parameter = "p" + parameters.size();
                    String comparison = term.exact() ? " = :" + parameter : " like :" + parameter + " escape '!'";
                    List<String> valueMatches = new ArrayList<>();
                    for (SearchField field : fields) {
                        if (term.field() != null ? java.util.Arrays.asList(term.field().split(",")).contains(field.key())
                                : descriptions || !field.descriptive()) {
                            valueMatches.add(field.expression().replace("@comparison@", comparison));
                        }
                    }
                    if (!valueMatches.isEmpty()) {
                        matches.addAll(valueMatches);
                        parameters.add(term.exact() ? value : "%" + escapeLike(value) + "%");
                    }
                }
                if (matches.isEmpty()) {
                    conditions.add("1 = 0");
                    continue;
                }
                conditions.add((term.excluded() ? "not " : "") + "(" + String.join(" or ", matches) + ")");
            }
            alternatives.add("(" + String.join(" and ", conditions) + ")");
        }

        TypedQuery<T> query = entityManager.createQuery("select r from " + entity + " r where "
                + available + (alternatives.isEmpty() ? "" : " and (" + String.join(" or ", alternatives) + ")")
                + " order by " + order, type);
        for (int i = 0; i < parameters.size(); i++) {
            query.setParameter("p" + i, parameters.get(i));
        }
        return query.getResultList();
    }

    /**
     * Builds the related-record expression used for matching associated values.
     *
     * @param from related-record query source
     * @param relationship relationship predicate connecting the records
     * @param fields related fields included in the comparison
     * @return related-record query expression
     */
    private static String related(String from, String relationship, List<String> fields) {
        List<String> matches = fields.stream().map(field -> match(field, "@comparison@")).toList();
        return "exists (select 1 from " + from + " where " + relationship + " and ("
                + String.join(" or ", matches) + "))";
    }

    /**
     * Builds a comparison expression for the supplied searchable field.
     *
     * @param field the field
     * @param comparison comparison expression
     * @return query comparison expression
     */
    private static String match(String field, String comparison) {
        // Explicit null check makes NOT behave consistently for absent values.
        return "(" + field + " is not null and lower(cast(" + field + " as String))" + comparison + ")";
    }

    /**
     * Escapes wildcard characters for a literal LIKE comparison.
     *
     * @param value the value
     * @return escaped search value
     */
    private static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
