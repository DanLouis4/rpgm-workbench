package com.danlouis.ttrpgmanager.search;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * Verifies search expression parsing, exclusions and filter combinations.
 *
 * @author Daniel Louis
 */
class SearchQueryParserTest {

    /**
     * Verifies that distinguishes exact and partial exclusions.
     */
    @Test
    void distinguishesExactAndPartialExclusions() {
        var partial = SearchQueryParser.parse("NOT fantasy").get(0).get(0);
        var exact = SearchQueryParser.parse("NOT \"Fantasy\"").get(0).get(0);
        assertTrue(partial.excluded());
        assertFalse(partial.exact());
        assertTrue(exact.excluded());
        assertTrue(exact.exact());
        assertEquals("fantasy", exact.value());
    }

    /**
     * Verifies that respects boolean precedence and implicit and.
     */
    @Test
    void respectsBooleanPrecedenceAndImplicitAnd() {
        var groups = SearchQueryParser.parse("fantasy NOT dark OR science adventure");
        assertEquals(2, groups.size());
        assertEquals(2, groups.get(0).size());
        assertTrue(groups.get(0).get(1).excluded());
        assertEquals("adventure", groups.get(1).get(1).value());
    }

    /**
     * Verifies that rejects malformed expressions.
     */
    @Test
    void rejectsMalformedExpressions() {
        for (String input : new String[] {"", "NOT", "OR fantasy", "fantasy AND", "\"fantasy", "fantasy OR OR horror", "\"\""}) {
            assertThrows(IllegalArgumentException.class, () -> SearchQueryParser.parse(input));
        }
    }

    /**
     * Verifies that treats quoted operators and sql punctuation as data.
     */
    @Test
    void treatsQuotedOperatorsAndSqlPunctuationAsData() {
        var term = SearchQueryParser.parse("\"' OR 1=1 --\"").get(0).get(0);
        assertTrue(term.exact());
        assertEquals("' or 1=1 --", term.value());
        assertEquals("not", SearchQueryParser.parse("\"NOT\"").get(0).get(0).value());
    }
    /**
     * Verifies that supports field specific exclusions and literal navbar search.
     */
    @Test
    void supportsFieldSpecificExclusionsAndLiteralNavbarSearch() {
        var term = SearchQueryParser.parse("NOT genre:\"fantasy\"").get(0).get(0);
        assertEquals("genre", term.field());
        assertTrue(term.exact());
        assertTrue(term.excluded());
        assertEquals("not fantasy", SearchQueryParser.literal("NOT fantasy").get(0).get(0).value());
        assertThrows(IllegalArgumentException.class, () -> SearchQueryParser.parse("unknown:value"));
    }

    /**
     * Verifies that combines filters with every boolean alternative.
     */
    @Test
    void combinesFiltersWithEveryBooleanAlternative() {
        var groups = SearchQueryParser.withFilters("fantasy OR horror", java.util.Map.of("filter_genre", "a'b"));
        assertTrue(groups.stream().allMatch(group -> group.size() == 2 && group.get(group.size() - 1).value().equals("a'b")));
    }
    /**
     * Verifies that combines excluded dynamic filters with every alternative.
     */
    @Test
    void combinesExcludedDynamicFiltersWithEveryAlternative() {
        var groups = SearchQueryParser.withFilters("name:Jon OR name:John", java.util.Map.of(
                "row_field_0", "system", "row_value_0", "GURPS", "row_not_0", "true",
                "row_field_1", "gender", "row_value_1", "Male"));
        assertEquals(2, groups.size());
        for (var group : groups) {
            assertEquals(3, group.size());
            assertTrue(group.get(1).excluded());
            assertTrue(group.get(1).exact());
            assertEquals("gurps", group.get(1).value());
            assertEquals("male", group.get(2).value());
        }
    }
}
