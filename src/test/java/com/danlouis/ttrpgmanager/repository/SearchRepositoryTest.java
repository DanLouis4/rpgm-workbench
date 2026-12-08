package com.danlouis.ttrpgmanager.repository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.danlouis.ttrpgmanager.entity.GameSystem;
import com.danlouis.ttrpgmanager.search.SearchQueryParser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

/**
 * Verifies parameter binding and wildcard escaping for repository searches.
 *
 * @author Daniel Louis
 */
class SearchRepositoryTest {

    /**
     * Verifies that binds search values and escapes wildcards.
     */
    @Test
    @SuppressWarnings("unchecked")
    void bindsSearchValuesAndEscapesWildcards() {
        EntityManager entityManager = mock(EntityManager.class);
        TypedQuery<GameSystem> query = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(GameSystem.class))).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of());

        SearchRepository repository = new SearchRepository(entityManager);
        repository.searchGameSystems(SearchQueryParser.parse("a%b_c! NOT \"' OR 1=1 --\""), false);

        ArgumentCaptor<String> statement = ArgumentCaptor.forClass(String.class);
        verify(entityManager).createQuery(statement.capture(), eq(GameSystem.class));
        assertFalse(statement.getValue().contains("a%b_c!"));
        assertFalse(statement.getValue().contains("' or 1=1 --"));
        assertTrue(statement.getValue().contains("like :p0 escape '!'"));
        assertTrue(statement.getValue().contains("not ("));
        verify(query).setParameter("p0", "%a!%b!_c!!%");
        verify(query).setParameter("p1", "' or 1=1 --");
    }
}
