package com.danlouis.ttrpgmanager.controller;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.CharacterProfile;
import com.danlouis.ttrpgmanager.entity.Image;
import com.danlouis.ttrpgmanager.form.CharacterForm;
import com.danlouis.ttrpgmanager.search.SearchCategory;
import com.danlouis.ttrpgmanager.search.SearchQueryParser.SearchSyntaxException;
import com.danlouis.ttrpgmanager.service.CharacterDetailsService;
import com.danlouis.ttrpgmanager.service.CharacterService;
import com.danlouis.ttrpgmanager.service.ImageService;
import com.danlouis.ttrpgmanager.service.SearchService;

import jakarta.validation.Valid;

/**
 * Handles browser requests for Character Management.
 *
 * <p>This iteration supports the existing public index and initial
 * Character creation. Create, browse, view, and owner-only update are supported.
 * Trash and purge are added in subsequent CRUD iterations.</p>
 *
 * @author Daniel Louis
 */
@Controller
@RequestMapping("/characters")
public class CharacterController {

    private final SearchService searchService;

    private final com.danlouis.ttrpgmanager.service.CharacterCampaignService membershipService;

    private final CharacterService characterService;
    private final CharacterDetailsService characterDetailsService;
    private final ImageService imageService;

    /**
     * Creates a controller with its Character business service.
     *
     * @param characterService business service for Characters
     * @param searchService service used to search and filter gallery records
     * @param characterDetailsService service used for character details operations
     * @param imageService service used for image operations
     * @param membershipService service used for com.danlouis.ttrpgmanager.service.character campaign operations
     */
    public CharacterController(CharacterService characterService,
            CharacterDetailsService characterDetailsService, ImageService imageService, com.danlouis.ttrpgmanager.service.CharacterCampaignService membershipService, SearchService searchService) {
        this.searchService = searchService;
        this.membershipService = membershipService;
        this.characterService = characterService;
        this.characterDetailsService = characterDetailsService;
        this.imageService = imageService;
    }

    /**
     * Displays the existing Characters gallery index.
     *
     * @param authentication current user, or null for guests
     * @param model page attributes for rendering accessible characters
     * @param keyword optional search expression
     * @param searchDescriptions whether descriptive text is searched
     * @param sort requested gallery sort order
     * @param filters submitted field-specific filters
     * @return the Character index view
     */
    @GetMapping
    public String charactersHome(Authentication authentication, Model model,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "true") boolean searchDescriptions,
            @RequestParam(defaultValue = "") String sort,
            @RequestParam Map<String, String> filters) {
        String username = authentication == null ? null : authentication.getName();
        List<Character> characters = characterService.getBrowsableCharacters(username);
        model.addAttribute("searchFilterOptions", searchService.getFilterOptions(characters));

        try {
            characters = searchService.filterGallery(characters, SearchCategory.CHARACTER, keyword,
                    searchDescriptions, sort, username, filters, record -> "/characters/" + record.getCharacterId(),
                    record -> Objects.requireNonNull(record).getCharacterName(),
                    record -> Objects.requireNonNull(record).getCreatedAt());
        } catch (SearchSyntaxException exception) {
            model.addAttribute("searchError", exception.getMessage());
            characters = List.of();
        }
        model.addAttribute("searchFilters", filters);
        model.addAttribute("moduleKeyword", keyword);
        model.addAttribute("moduleDescriptions", searchDescriptions);
        model.addAttribute("moduleSort", sort);
        model.addAttribute("characters", characters);

        return "characters/index";
    }

    /**
     * Displays a Character profile when the record is visible to the visitor.
     *
     * @param characterId identifier of the requested Character
     * @param authentication current identity, or null for an anonymous visitor
     * @param model model attributes for the Character profile
     * @return profile view, or Characters index when unavailable
     */
    @GetMapping("/{characterId}")
    public String showCharacter(@PathVariable Long characterId,
            Authentication authentication, Model model) {
        String username = authentication == null ? null : authentication.getName();
        try {
            Character character = characterService.getViewableCharacterById(characterId, username);
            model.addAttribute("character", character);
            model.addAttribute("canManageCharacter", characterService.isOwner(character, username));
            model.addAttribute("membershipHistory", membershipService.history(character, username));
            model.addAttribute("applicationCandidates", membershipService.applicationCandidates(character, username));
            model.addAttribute("characterProfile", characterDetailsService.getProfile(characterId, username));
            model.addAttribute("characterOptions", characterDetailsService.getOptions(characterId, username));
            model.addAttribute("characterStats", characterDetailsService.getStats(characterId, username));
            return "characters/profile";
        } catch (IllegalArgumentException exception) {
            return "redirect:/characters?status=unavailable";
        }
    }

    /**
     * Displays the initial Character creation form.
     *
     * @param gameSystemId optional Game System identifier to preselect
     * @param authentication authenticated user's identity
     * @param model values used by the Thymeleaf form
     * @return Character creation view
     * @param campaignId identifier of the Campaign
     */
    @GetMapping("/create")
    public String showCreateForm(@RequestParam(required = false) Long gameSystemId,
            @RequestParam(required = false) Long campaignId,
            Authentication authentication, Model model) {
        String username = authentication.getName();
        CharacterForm form = new CharacterForm();
        var systems = characterService.getGameSystemsForCreation(username);
        if (campaignId != null) {
            try {
                var campaign = membershipService.creationCampaign(campaignId, username);
                gameSystemId = campaign.getGameSystem().getGameSystemId();
                final Long requiredSystemId = gameSystemId;
                if (systems.stream().noneMatch(system -> requiredSystemId.equals(system.getGameSystemId())))
                    return "redirect:/campaigns/" + campaignId + "?status=unavailable";
                model.addAttribute("creationCampaign", campaign);
                model.addAttribute("creationCampaignOwned", campaign.getOwner().getUsername().equals(username));
            } catch (IllegalArgumentException | SecurityException exception) {
                return "redirect:/campaigns?status=unavailable";
            }
        }
        final Long selectedId = gameSystemId;
        if (gameSystemId != null && systems.stream()
                .anyMatch(system -> selectedId.equals(system.getGameSystemId()))) {
            form.setGameSystemId(gameSystemId);
        }
        model.addAttribute("characterForm", form);
        model.addAttribute("gameSystems", systems);
        model.addAttribute("formMode", "create");
        return "characters/form";
    }

    /**
     * Validates and creates a new Character, or redisplays errors.
     *
     * @param characterForm submitted Character values
     * @param bindingResult field-level validation errors
     * @param authentication authenticated user's identity
     * @param model values for redisplaying the creation form
     * @param redirectAttributes success notification for the next request
     * @return index redirect on success; form view on validation error
     * @param campaignId identifier of the Campaign
     */
    @PostMapping("/create")
    public String createCharacter(
            @Valid @ModelAttribute("characterForm") CharacterForm characterForm,
            BindingResult bindingResult, @RequestParam(required = false) Long campaignId, Authentication authentication,
            Model model, RedirectAttributes redirectAttributes) {
        String username = authentication.getName();
        if (campaignId != null) {
            try {
                var campaign = membershipService.creationCampaign(campaignId, username);
                model.addAttribute("creationCampaign", campaign);
                model.addAttribute("creationCampaignOwned", campaign.getOwner().getUsername().equals(username));
                if (!campaign.getGameSystem().getGameSystemId().equals(characterForm.getGameSystemId())) {
                    bindingResult.reject("character.system", "Character must use the Campaign Game System.");
                }
            } catch (IllegalArgumentException | SecurityException exception) {
                redirectAttributes.addFlashAttribute("error", exception.getMessage());
                return "redirect:/campaigns";
            }
        }
        if (!bindingResult.hasErrors()) {
            try {
                Character saved = campaignId == null ? characterService.createCharacter(username, characterForm)
                        : characterService.createCharacterForCampaign(username, characterForm, campaignId);
                saveCharacterImage(saved.getCharacterId(), username, characterForm);
                redirectAttributes.addFlashAttribute("message",
                        "Character \"" + saved.getCharacterName() + "\" created successfully."
                        + (campaignId == null ? "" : Boolean.TRUE.equals(model.getAttribute("creationCampaignOwned"))
                                ? " Added to Campaign." : " Membership request sent."));
                return "redirect:/characters/" + saved.getCharacterId();
            } catch (IllegalArgumentException | SecurityException exception) {
                bindingResult.reject("character.create", exception.getMessage());
            }
        }
        model.addAttribute("gameSystems", characterService.getGameSystemsForCreation(username));
        model.addAttribute("formMode", "create");
        return "characters/form";
    }
    // -------------------- Character Updating -------------------- //

    /**
     * Opens the editing form for an existing Character owned by the current user.
     * The Game System association is retained and cannot be changed by editing.
     *
     * @param characterId identifier of the Character to edit
     * @param authentication authenticated Character owner
     * @param model attributes required by the shared Character form
     * @return edit form or safe redirect when ownership or availability fails
     */
    @GetMapping("/{characterId}/edit")
    public String editCharacter(@PathVariable Long characterId,
            Authentication authentication, Model model) {
        String username = authentication == null ? null : authentication.getName();
        try {
            Character character = characterService.getManageableCharacterById(characterId, username);
            CharacterForm form = new CharacterForm();
            form.setGameSystemId(character.getGameSystem().getGameSystemId());
            form.setCharacterName(character.getCharacterName());
            form.setCharacterType(character.getCharacterType());
            form.setVisibility(character.getVisibility());
            form.setImageUrl(character.getImageUrl());
            CharacterProfile profile = characterDetailsService.getProfile(characterId, username);
            if (profile != null) populateProfileForm(form, profile);
            imageService.getImageForCharacter(characterId).ifPresent(image -> {
                form.setImageAssetId(image.getCloudinaryAssetId());
                form.setImagePublicId(image.getCloudinaryPublicId());
                form.setImageUrl(image.getImageUrl());
            });
            model.addAttribute("characterForm", form);
            model.addAttribute("characterId", characterId);
            model.addAttribute("formMode", "edit");
            model.addAttribute("selectedGameSystem", character.getGameSystem());
            return "characters/form";
        } catch (SecurityException exception) {
            return "redirect:/characters?status=unauthorized";
        } catch (IllegalArgumentException exception) {
            return "redirect:/characters?status=unavailable";
        }
    }

    /**
     * Validates the edit request and updates only owner-editable fields.
     * Ownership and the original Game System relationship are enforced by
     * the service even if a request is submitted without using the form.
     *
     * @param characterId identifier of the Character being changed
     * @param characterForm submitted editable Character values
     * @param bindingResult validation result for the submitted form
     * @param authentication authenticated user
     * @param model attributes used when redisplaying the form on error
     * @param redirectAttributes success message on redirect
     * @return Character profile redirect on success, or edit form on error
     */
    @PostMapping("/{characterId}/edit")
    public String updateCharacter(@PathVariable Long characterId,
            @Valid @ModelAttribute("characterForm") CharacterForm characterForm,
            BindingResult bindingResult, Authentication authentication,
            Model model, RedirectAttributes redirectAttributes) {
        String username = authentication == null ? null : authentication.getName();
        Character original;
        try {
            original = characterService.getManageableCharacterById(characterId, username);
        } catch (SecurityException exception) {
            return "redirect:/characters?status=unauthorized";
        } catch (IllegalArgumentException exception) {
            return "redirect:/characters?status=unavailable";
        }

        if (!bindingResult.hasErrors()) {
            try {
                Character updated = characterService.updateCharacter(characterId, username, characterForm);
                saveCharacterImage(characterId, username, characterForm);
                redirectAttributes.addFlashAttribute("message",
                        "Character \"" + updated.getCharacterName() + "\" updated successfully.");
                return "redirect:/characters/" + characterId;
            } catch (IllegalArgumentException exception) {
                bindingResult.reject("character.update", exception.getMessage());
            }
        }
        model.addAttribute("characterId", characterId);
        model.addAttribute("formMode", "edit");
        model.addAttribute("selectedGameSystem", original.getGameSystem());
        return "characters/form";
    }

    // -------------------- Character Deletion -------------------- //

    /**
     * Soft-deletes an owned Character and redirects to the authenticated dashboard.
     *
     * @param characterId Character identifier
     * @param authentication authenticated user
     * @param redirectAttributes success or error feedback
     * @return dashboard redirect, or Characters index on failure
     */
    @PostMapping("/{characterId}/delete")
    public String deleteCharacter(@PathVariable Long characterId,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        String username = authentication == null ? null : authentication.getName();
        try {
            String name = characterService.deleteCharacter(characterId, username);
            redirectAttributes.addFlashAttribute("message",
                    "Character \"" + name + "\" moved to the Trash Bin.");
            return "redirect:/dashboard";
        } catch (SecurityException exception) {
            return "redirect:/characters?status=unauthorized";
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("error", exception.getMessage());
            return "redirect:/characters";
        }
    }



    // -------------------- Profile and Portrait Helpers -------------------- //

    /**
     * Maps stored optional profile values into the shared Create/Edit form.
     *
     * @param form submitted form data
     * @param profile the profile
     */
    private void populateProfileForm(CharacterForm form, CharacterProfile profile) {
        form.setDescription(profile.getDescription());
        form.setAge(profile.getAge());
        form.setGender(profile.getGender());
        form.setHeight(profile.getHeight());
        form.setWeight(profile.getWeight());
        form.setSpecialCharacteristics(profile.getSpecialCharacteristics());
    }

    /**
     * Applies a newly uploaded portrait or explicit removal after record creation.
     *
     * @param characterId identifier of the Character
     * @param username username of the requesting user
     * @param form submitted form data
     */
    private void saveCharacterImage(Long characterId, String username, CharacterForm form) {
        if (form.isImageRemoved()) {
            imageService.deleteCharacterImage(characterId, username);
        } else if (form.getImageAssetId() != null && !form.getImageAssetId().isBlank()) {
            Image previous = imageService.getImageForCharacter(characterId).orElse(null);
            if (previous == null || !form.getImageAssetId().equals(previous.getCloudinaryAssetId())) {
                imageService.saveCharacterImage(characterId, username,
                        form.getImageAssetId(), form.getImagePublicId(), form.getImageUrl());
            }
        }
    }


}
