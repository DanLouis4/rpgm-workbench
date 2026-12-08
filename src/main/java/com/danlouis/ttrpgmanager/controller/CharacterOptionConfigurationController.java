package com.danlouis.ttrpgmanager.controller;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.CharacterOption;
import com.danlouis.ttrpgmanager.service.CharacterDetailsService;
import com.danlouis.ttrpgmanager.service.CharacterOptionConfigurationService;
import com.danlouis.ttrpgmanager.service.CharacterService;

/**
 * Handles owner-only Character option configuration, using the selected Game
 * System's existing System Terms, Option Groups, and Option Values.
 *
 * @author Daniel Louis
 */
@Controller
@RequestMapping("/characters/{characterId}/configure/options")
public class CharacterOptionConfigurationController {

    private final CharacterService characterService;
    private final CharacterDetailsService detailsService;
    private final CharacterOptionConfigurationService configurationService;

    /**
     * Constructs a CharacterOptionConfigurationController instance with the supplied dependencies.
     *
     * @param characterService service used for character operations
     * @param detailsService service used for character details operations
     * @param configurationService service used for character option configuration operations
     */
    public CharacterOptionConfigurationController(CharacterService characterService,
            CharacterDetailsService detailsService,
            CharacterOptionConfigurationService configurationService) {
        this.characterService = characterService;
        this.detailsService = detailsService;
        this.configurationService = configurationService;
    }

    /**
     * Displays the configurable options for a Character the user may manage.
     *
     * @param characterId identifier of the Character
     * @param authentication current Spring Security authentication
     * @param model model used to supply view attributes
     * @return Character option configuration view
     */
    @GetMapping
    public String showOptions(@PathVariable Long characterId,
            Authentication authentication, Model model) {
        String username = authentication == null ? null : authentication.getName();
        try {
            Character character = characterService.getManageableCharacterById(characterId, username);
            List<CharacterOption> selectedOptions = detailsService.getOptions(characterId, username);
            Set<Long> selectedIds = new HashSet<>();
            for (CharacterOption selection : selectedOptions) {
                selectedIds.add(selection.getOptionValue().getOptionValueId());
            }
            model.addAttribute("character", character);
            model.addAttribute("termSections", configurationService.getSections(characterId, username));
            model.addAttribute("selectedOptionIds", selectedIds);
            return "characters/configure-options";
        } catch (IllegalArgumentException exception) {
            return "redirect:/characters?status=unavailable";
        }
    }

    /**
     * Processes submitted Character option selections through the configuration services.
     *
     * @param characterId identifier of the Character
     * @param submittedIds submitted option value identifiers
     * @param singleSelections submitted single-choice selections by group
     * @param authentication current Spring Security authentication
     * @param redirectAttributes redirect attributes used to carry feedback
     * @return redirect for the Character option workflow
     */
    @PostMapping
    public String saveOptions(@PathVariable Long characterId,
            @RequestParam(value = "optionValueIds", required = false) List<String> submittedIds,
            @RequestParam Map<String, String> singleSelections,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication == null ? null : authentication.getName();
        try {
            List<Long> selectionIds = new ArrayList<>();
            if (submittedIds != null) {
                for (String raw : submittedIds) {
                    if (raw != null && !raw.isBlank()) {
                        selectionIds.add(Long.valueOf(raw));
                    }
                }
            }
            for (Map.Entry<String, String> entry : singleSelections.entrySet()) {
                if (entry.getKey().startsWith("singleGroup_")
                        && entry.getValue() != null && !entry.getValue().isBlank()) {
                    selectionIds.add(Long.valueOf(entry.getValue()));
                }
            }
            detailsService.replaceOptions(characterId, username, selectionIds);
            redirectAttributes.addFlashAttribute("message", "Character options saved successfully.");
            return "redirect:/characters/" + characterId;
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
            return "redirect:/characters/" + characterId + "/configure/options";
        }
    }
}
