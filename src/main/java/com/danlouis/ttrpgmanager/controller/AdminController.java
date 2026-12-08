package com.danlouis.ttrpgmanager.controller;

import java.util.List;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.danlouis.ttrpgmanager.entity.ModerationCase.ContentType;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Reason;
import com.danlouis.ttrpgmanager.entity.ModerationCase.Status;
import com.danlouis.ttrpgmanager.service.AdminService;
import com.danlouis.ttrpgmanager.service.ModerationCaseService;

/**
 * Handles administrator-only account and moderation requests.
 *
 * @author Daniel Louis
 */
@Controller
@RequestMapping("/admin")
public class AdminController {
    private final AdminService adminService;
    private final ModerationCaseService moderationService;

    /**
     * Constructs an AdminController instance with the supplied dependencies.
     *
     * @param adminService service used for admin operations
     * @param moderationService service used for moderation case operations
     */
    public AdminController(AdminService adminService, ModerationCaseService moderationService) {
        this.adminService = adminService;
        this.moderationService = moderationService;
    }

    /**
     * Displays the requested administrative tab and applies its search and filter criteria.
     *
     * @param tab requested administrative tab
     * @param query search text used to filter records
     * @param type category of the associated content
     * @param visibility requested content visibility filter
     * @param status requested moderation or membership status
     * @param authentication current Spring Security authentication
     * @param model model used to supply view attributes
     * @return Admin Controls view
     */
    @GetMapping
    public String showAdminControls(@RequestParam(defaultValue = "reports") String tab,
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) ContentType type,
            @RequestParam(defaultValue = "") String visibility,
            @RequestParam(required = false) Status status, Authentication authentication, Model model) {

        String username = authentication.getName();

        moderationService.requireAdministrator(username);

        if (!List.of("users", "content", "reports", "flagged").contains(tab)) {
            tab = "reports";
        }

        String keyword = query.trim().toLowerCase(Locale.ROOT);

        model.addAttribute("tab", tab);
        model.addAttribute("query", query);
        model.addAttribute("type", type);
        model.addAttribute("types", ContentType.values());
        model.addAttribute("visibility", visibility);
        model.addAttribute("status", status);
        model.addAttribute("statuses", Status.values());


        switch (tab) {

            case "users" -> model.addAttribute("accounts", adminService.getUsers(username).stream()
                        .filter(u -> u.username().toLowerCase(java.util.Locale.ROOT).contains(keyword)).toList());

            case "reports" -> model.addAttribute("cases", moderationService.getCases(username).stream()
                        .filter(c -> type == null || c.getContentType() == type)
                        .filter(c -> status == null || c.getStatus() == status)
                        .filter(c -> c.getContentName().toLowerCase(java.util.Locale.ROOT).contains(keyword)).toList());

            default -> model.addAttribute("records", adminService.getContent(username, query, type, tab.equals("flagged")).stream()
                        .filter(r -> visibility.isBlank() || r.visibility().equalsIgnoreCase(visibility)).toList());

        }

        return "admin/index";
    }

    /**
     * Displays the read-only administrative inspection of a content record.
     *
     * @param type category of the associated content
     * @param id identifier of the target record
     * @param authentication current Spring Security authentication
     * @param model model used to supply view attributes
     * @return administrative inspection view
     */
    @GetMapping("/content/{type}/{id}")
    public String inspect(@PathVariable ContentType type, @PathVariable Long id,
            Authentication authentication, Model model) {
        model.addAttribute("inspection", adminService.inspect(type, id, authentication.getName()));
        model.addAttribute("reasons", Reason.values());
        return "admin/inspection";
    }

    /**
     * Submits an administrator-initiated moderation case and supplies feedback for the
     * resulting redirect.
     *
     * @param type category of the associated content
     * @param id identifier of the target record
     * @param reason reason selected for the moderation case
     * @param comment additional comments supplied for the operation
     * @param authentication current Spring Security authentication
     * @param redirect redirect attributes used to carry feedback
     * @return redirect to the case list or inspection page
     */
    @PostMapping("/content/{type}/{id}/report")
    public String initiate(@PathVariable ContentType type, @PathVariable Long id,
            @RequestParam Reason reason, @RequestParam(required = false) String comment,
            Authentication authentication, RedirectAttributes redirect) {
        try {
            moderationService.submit(type, id, reason, comment, authentication.getName(), true);
            redirect.addFlashAttribute("moderationMessage", "Moderation case created.");
            return "redirect:/admin?tab=reports";
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("moderationError", ex.getMessage());
            return "redirect:/admin/content/" + type.name() + "/" + id;
        }
    }

    /**
     * Processes a moderation decision and supplies success or validation feedback.
     *
     * @param id identifier of the target record
     * @param status requested moderation or membership status
     * @param comment additional comments supplied for the operation
     * @param authentication current Spring Security authentication
     * @param redirect redirect attributes used to carry feedback
     * @return redirect to the moderation case list
     */
    @PostMapping("/cases/{id}/review")
    public String review(@PathVariable Long id, @RequestParam Status status,
            @RequestParam String comment, Authentication authentication, RedirectAttributes redirect) {
        try {
            moderationService.review(id, status, comment, authentication.getName());
            redirect.addFlashAttribute("moderationMessage", "Moderation decision saved.");
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("moderationError", ex.getMessage());
        }
        return "redirect:/admin?tab=reports";
    }

    /**
     * Processes a change to an account's permitted role ceiling and enabled status.
     *
     * @param id identifier of the target record
     * @param maxRole maximum permitted functional role
     * @param enabled whether the account is enabled
     * @param authentication current Spring Security authentication
     * @param redirect redirect attributes used to carry feedback
     * @return redirect to the user administration tab
     */
    @PostMapping("/users/{id}")
    public String updateUser(@PathVariable Long id, @RequestParam String maxRole,
            @RequestParam boolean enabled, Authentication authentication, RedirectAttributes redirect) {
        adminService.updateUser(id, maxRole, enabled, authentication.getName());
        redirect.addFlashAttribute("moderationMessage", "Account updated.");
        return "redirect:/admin?tab=users";
    }
}
