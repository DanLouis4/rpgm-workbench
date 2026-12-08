package com.danlouis.ttrpgmanager.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts user search expressions into OR groups of AND conditions.
 * Quoted values match entire fields; unquoted values match substrings.
 * No user-supplied text is interpreted as SQL or JPQL.
 *
 * @author Daniel Louis
 */
public final class SearchQueryParser {

    public static final int MAX_LENGTH = 256;
    private static final int MAX_TERMS = 12;
    private static final Pattern TOKEN = Pattern.compile("(?:([a-zA-Z_]+):)?(?:\"([^\"]*)\"|([^\\s\":]+))");

    private static final Set<String> FIELDS = Set.of("name", "user", "owner", "genre", "ruleset",
            "system", "description", "overview", "terminology", "group", "option", "section",
            "gender", "special_characteristics", "type");

    /**
     * Constructs a SearchQueryParser instance.
     */
    private SearchQueryParser() {
    }

    /**
     * Indicates that a submitted search expression could not be parsed.
     */
    public static class SearchSyntaxException extends IllegalArgumentException {
        /**
         * Constructs a SearchSyntaxException instance with the supplied values.
         *
         * @param message the message
         */
        public SearchSyntaxException(String message) {
            super(message);
        }
    }

    /**
     * Represents one validated search condition.
     *
     * @param field optional allowlisted field key
     * @param value normalized search value
     * @param exact whether to match the entire field
     * @param excluded whether to negate the match
     * @param choices alternative exact values for one field
     */
    public record SearchTerm(String field, String value, boolean exact, boolean excluded, List<String> choices) {

        /**
         * Constructs a single-value search condition.
         *
         * @param field optional allowlisted field key
         * @param value normalized search value
         * @param exact whether to match the entire field
         * @param excluded whether to negate the match
         */
        public SearchTerm(String field, String value, boolean exact, boolean excluded) {
            this(field, value, exact, excluded, List.of(value));
        }
    }

    /**
     * Parses NOT, AND, OR and implicit AND, in that order of precedence.
     *
     * @param keyword user-entered search expression
     * @return immutable groups of search terms
     */
    public static List<List<SearchTerm>> parse(String keyword) {
        if (keyword == null || keyword.isBlank() || keyword.length() > MAX_LENGTH) {
            throw new SearchSyntaxException("Enter a search expression of 1 to 256 characters.");
        }

        List<List<SearchTerm>> groups = new ArrayList<>();
        List<SearchTerm> group = new ArrayList<>();
        Matcher matcher = TOKEN.matcher(keyword);
        boolean excluded = false;
        boolean needsTerm = true;
        int position = 0;
        int count = 0;

        while (matcher.find()) {
            if (!keyword.substring(position, matcher.start()).isBlank()
                    || (position > 0 && position == matcher.start())) {
                throw invalidExpression();
            }
            position = matcher.end();
            String field = matcher.group(1) == null ? null : matcher.group(1).toLowerCase(Locale.ROOT);
            boolean exact = matcher.group(2) != null;
            String value = exact ? matcher.group(2) : matcher.group(3);
            if (field != null && !FIELDS.contains(field)) {
                throw new SearchSyntaxException("Unknown search field: " + field);
            }
            String operator = value.toUpperCase(Locale.ROOT);

            if (field == null && !exact && "NOT".equals(operator)) {
                if (excluded) {
                    throw invalidExpression();
                }
                excluded = true;
                needsTerm = true;
            } else if (field == null && !exact && ("AND".equals(operator) || "OR".equals(operator))) {
                if (needsTerm) {
                    throw invalidExpression();
                }
                if ("OR".equals(operator)) {
                    groups.add(List.copyOf(group));
                    group.clear();
                }
                needsTerm = true;
            } else {
                if (value.isBlank() || ++count > MAX_TERMS) {
                    throw new SearchSyntaxException("Use up to 12 non-empty search terms.");
                }
                group.add(new SearchTerm(field, value.toLowerCase(Locale.ROOT), exact, excluded));
                excluded = false;
                needsTerm = false;
            }
        }

        if (needsTerm || !keyword.substring(position).isBlank()) {
            throw invalidExpression();
        }
        groups.add(List.copyOf(group));
        return List.copyOf(groups);
    }

    /**
     * Creates a literal partial-match expression for the navbar search.
     *
     * @param keyword user-entered keyword
     * @return a single literal search condition
     */
    public static List<List<SearchTerm>> literal(String keyword) {

        if (keyword == null || keyword.isBlank() || keyword.length() > MAX_LENGTH) {
            throw new SearchSyntaxException("Enter a keyword of 1 to 256 characters.");
        }
        return List.of(List.of(new SearchTerm(null, keyword.trim().toLowerCase(Locale.ROOT), false, false)));
    }

    /**
     * Combines an advanced expression with explicitly supplied field filters.
     *
     * @param keyword user-entered search expression, which may be empty
     * @param filters submitted field filters
     * @return search groups with the filters applied to every alternative
     */
    public static List<List<SearchTerm>> withFilters(String keyword, Map<String, String> filters) {

        List<SearchTerm> terms = new ArrayList<>();
        for (String field : FIELDS.stream().sorted().toList()) {
            String value = filters.get("filter_" + field);
            if (value != null && !value.isBlank()) {
                if (value.length() > MAX_LENGTH) {
                    throw new SearchSyntaxException("Filter values must not exceed 256 characters.");
                }
                boolean exact = "gender".equals(field) || "type".equals(field);
                terms.add(new SearchTerm(field, value.trim().toLowerCase(Locale.ROOT), exact, false));
            }
        }
        for (int index = 0; index < MAX_TERMS; index++) {
            String field = filters.get("row_field_" + index);
            String value = filters.get("row_value_" + index);
            if (value == null || value.isBlank()) {
                continue;
            }
            if (field == null || !FIELDS.contains(field) || value.length() > MAX_LENGTH) {
                throw new SearchSyntaxException("Invalid filter field or value.");
            }
            boolean exact = Set.of("system", "genre", "ruleset", "gender", "type", "owner", "user").contains(field);
            boolean excluded = "true".equals(filters.get("row_not_" + index));
            terms.add(new SearchTerm(field, value.trim().toLowerCase(Locale.ROOT), exact, excluded));
        }
        if (terms.size() > MAX_TERMS) {
            throw new SearchSyntaxException("Use up to 12 filter conditions.");
        }
        if (keyword.isBlank()) {
            return terms.isEmpty() ? List.of() : List.of(List.copyOf(terms));
        }
        return parse(keyword).stream().map(group -> {
            if (group.size() + terms.size() > MAX_TERMS) {
                throw new SearchSyntaxException("Use up to 12 search terms and filters per alternative.");
            }
            List<SearchTerm> combined = new ArrayList<>(group);
            combined.addAll(terms);
            return List.copyOf(combined);
        }).toList();
    }

    /**
     * Creates the validation exception used for malformed search expressions.
     *
     * @return exception describing an invalid search expression
     */
    private static IllegalArgumentException invalidExpression() {
        return new SearchSyntaxException("Invalid search expression. Check operators and quotation marks.");
    }
}
