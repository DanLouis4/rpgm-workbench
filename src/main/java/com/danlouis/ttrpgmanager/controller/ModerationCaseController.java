package com.danlouis.ttrpgmanager.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.danlouis.ttrpgmanager.entity.ModerationCase.ContentType;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Reason;
import com.danlouis.ttrpgmanager.service.ModerationCaseService;

/**
 * Handles authenticated user content reports.
 *
 * @author Daniel Louis
 */
@Controller
@RequestMapping("/moderation")
public class ModerationCaseController {
    private final ModerationCaseService moderationService;

    /**
     * Constructs a ModerationCaseController instance with the supplied dependencies.
     *
     * @param moderationService service used for moderation case operations
     */
    public ModerationCaseController(ModerationCaseService moderationService) {
        this.moderationService = moderationService;
    }

    /**
     * Processes an authenticated user report and redirects to the corresponding content
     * profile with submission feedback.
     *
     * @param type category of the associated content
     * @param id identifier of the target record
     * @param reason reason selected for the moderation case
     * @param comment additional comments supplied for the operation
     * @param authentication current Spring Security authentication
     * @param redirect redirect attributes used to carry feedback
     * @return redirect to the reported content profile
     */
    @PostMapping("/{type}/{id}/report")
    public String report(@PathVariable ContentType type, @PathVariable Long id,
            @RequestParam Reason reason, @RequestParam(required = false) String comment,
            Authentication authentication, RedirectAttributes redirect) {
        try {
            moderationService.submit(type, id, reason, comment, authentication.getName(), false);
            redirect.addFlashAttribute("moderationMessage", "Your report has been submitted for review.");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("moderationError", ex.getMessage());
        }
        String path = switch (type) {
            case GAME_SYSTEM -> "/systems/";
            case CAMPAIGN -> "/campaigns/";
            case CHARACTER -> "/characters/";
        };
        return "redirect:" + path + id;
    }
}
