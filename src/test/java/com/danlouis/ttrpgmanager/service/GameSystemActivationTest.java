package com.danlouis.ttrpgmanager.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.danlouis.ttrpgmanager.entity.*;
import com.danlouis.ttrpgmanager.form.GameSystemForm;
import com.danlouis.ttrpgmanager.repository.*;

/**
 * Verifies Game System activation and ownership rules.
 *
 * @author Daniel Louis
 */
class GameSystemActivationTest {
    private final UserRepository users = mock(UserRepository.class);
    private final GameSystemRepository systems = mock(GameSystemRepository.class);
    private final GameSystemService service = new GameSystemService(users, systems,
            mock(SystemTermRepository.class), mock(OptionGroupRepository.class),
            mock(OptionValueRepository.class), mock(StatDefinitionRepository.class),
            mock(CampaignRepository.class), mock(GameSystemPurgeRepository.class));
    private final User owner = new User();
    private final GameSystem system = new GameSystem();

    /**
     * Initializes the mocked repositories and service used by the activation tests.
     */
    @BeforeEach
    void setup() {
        owner.setUserId(1L);
        owner.setUsername("designer");
        owner.setRole(new Role("GAME_DESIGNER", "Designer"));
        system.setOwner(owner);
        system.setGameSystemId(6L);
        system.setName("Herox RPG");
        when(users.findByUsername("designer")).thenReturn(Optional.of(owner));
        when(systems.findByGameSystemId(6L)).thenReturn(Optional.of(system));
        when(systems.save(any(GameSystem.class))).thenAnswer(i -> i.getArgument(0));
    }

    /**
     * Verifies that new system defaults active in form but can be saved inactive.
     */
    @Test
    void newSystemDefaultsActiveInFormButCanBeSavedInactive() {
        assertTrue(new GameSystemForm().getIsActive());
        GameSystem created = service.createGameSystem("designer", "Herox RPG",
                null, null, null, null, null, false, true, false);
        assertFalse(created.isActive());
        assertTrue(created.isPublic());
    }

    /**
     * Verifies that owner can reactivate and deactivate without changing visibility.
     */
    @Test
    void ownerCanReactivateAndDeactivateWithoutChangingVisibility() {
        system.setActive(false);
        assertTrue(update(true).isActive());
        assertTrue(system.isPublic());
        assertFalse(update(false).isActive());
        assertTrue(system.isPublic());
    }

    /**
     * Verifies that deleted system cannot be reactivated through edit.
     */
    @Test
    void deletedSystemCannotBeReactivatedThroughEdit() {
        system.setDeleted(true);
        system.setActive(false);
        assertThrows(IllegalArgumentException.class, () -> update(true));
        assertFalse(system.isActive());
        verify(systems, never()).save(any(GameSystem.class));
    }

    /**
     * Verifies that other designer cannot reactivate system.
     */
    @Test
    void otherDesignerCannotReactivateSystem() {
        User other = new User();
        other.setUserId(2L);
        other.setRole(new Role("GAME_DESIGNER", "Designer"));
        when(users.findByUsername("other")).thenReturn(Optional.of(other));
        assertThrows(SecurityException.class, () -> service.updateGameSystem(6L,
                "other", "Herox RPG", null, null, null, null, null, true, true, false));
        verify(systems, never()).save(any(GameSystem.class));
    }

    /**
     * Invokes the Game System update workflow with the requested active state.
     *
     * @param active the active state
     * @return updated Game System
     */
    private GameSystem update(boolean active) {
        return service.updateGameSystem(6L, "designer", "Herox RPG",
                null, null, null, null, null, active, true, false);
    }
}
