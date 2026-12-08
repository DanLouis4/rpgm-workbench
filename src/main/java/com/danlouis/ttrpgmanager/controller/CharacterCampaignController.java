package com.danlouis.ttrpgmanager.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.danlouis.ttrpgmanager.service.CharacterCampaignService;

/**
 * Handles authenticated membership actions.
 */
@Controller
@RequestMapping("/memberships")
public class CharacterCampaignController {
    private final CharacterCampaignService service;
    /**
     * Constructs a CharacterCampaignController instance with the supplied dependencies.
     *
     * @param service service used for character campaign operations
     */
    public CharacterCampaignController(CharacterCampaignService service) { this.service = service; }

    /**
     * Processes a Character-Campaign membership action and redirects with feedback.
     *
     * @param action requested membership action
     * @param characterId identifier of the Character
     * @param campaignId identifier of the Campaign
     * @param source origin of the request or case
     * @param authentication current Spring Security authentication
     * @param redirect redirect attributes used to carry feedback
     * @return redirect to the relevant membership workflow
     */
    @PostMapping("/{action}")
    public String change(@PathVariable String action, @RequestParam Long characterId,
            @RequestParam Long campaignId, @RequestParam(defaultValue = "dashboard") String source,
            Authentication authentication, RedirectAttributes redirect) {
        try {
            String username = authentication.getName();
            switch (action) {
                case "request" -> service.request(characterId, campaignId, username);
                case "approve" -> service.review(characterId, campaignId, username, true);
                case "reject" -> service.review(characterId, campaignId, username, false);
                case "withdraw" -> service.withdraw(characterId, campaignId, username);
                case "leave" -> service.leave(characterId, campaignId, username);
                default -> throw new IllegalArgumentException("Unknown membership action.");
            }
            redirect.addFlashAttribute("membershipMessage", "Membership updated.");
        } catch (SecurityException | IllegalArgumentException ex) {
            redirect.addFlashAttribute("membershipError", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("membershipError", "Membership could not be saved. The Character may already have an active membership.");
        }
        return switch (source) {
            case "index" -> "redirect:/campaigns";
            case "campaign" -> "redirect:/campaigns/" + campaignId + "#characters-pane";
            case "character" -> "redirect:/characters/" + characterId + "#character-campaign-pane";
            default -> "redirect:/dashboard";
        };
    }
}
