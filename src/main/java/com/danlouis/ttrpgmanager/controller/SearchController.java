package com.danlouis.ttrpgmanager.controller;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.danlouis.ttrpgmanager.entity.Image;
import com.danlouis.ttrpgmanager.search.SearchCategory;
import com.danlouis.ttrpgmanager.search.SearchQueryParser.SearchSyntaxException;
import com.danlouis.ttrpgmanager.search.SearchResult;
import com.danlouis.ttrpgmanager.service.ImageService;
import com.danlouis.ttrpgmanager.service.SearchService;

/**
 * Handles global search requests from the shared navigation bar.
 *
 * @author Daniel Louis
 */
@Controller
@RequestMapping("/search")
public class SearchController {

    private static final int PAGE_SIZE = 25;
    private final SearchService searchService;
    private final ImageService imageService;

    /**
     * Constructs the SearchController with its required service.
     *
     * @param searchService service used to retrieve matching records
     * @param imageService service used to retrieve gallery images
     */
    public SearchController(SearchService searchService, ImageService imageService) {

        this.searchService = searchService;
        this.imageService = imageService;
    }

    // -------------------- Search Navigation -------------------- //

    /**
     * Displays the supported search syntax.
     *
     * @return the Search Help template
     */
    @GetMapping("/help")
    public String help() {
        return "search/help";
    }

    /**
     * Displays search results and the Advanced Search form.
     *
     * @param category category of records to search
     * @param keyword keyword or advanced search expression
     * @param searchDescriptions whether descriptive content is searched
     * @param advanced whether to interpret advanced search syntax
     * @param page requested results page
     * @param filters submitted field-specific filters
     * @param authentication current visitor identity
     * @param model model used to supply results and search criteria
     * @return the Search index template
     */
    @GetMapping
    public String search(@RequestParam(defaultValue = "ALL") SearchCategory category,
            @RequestParam(defaultValue = "") String keyword,
            @RequestParam(defaultValue = "true") boolean searchDescriptions,
            @RequestParam(defaultValue = "false") boolean advanced,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam Map<String, String> filters,
            Authentication authentication, Model model) {

        String username = authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                ? authentication.getName() : null;

        List<SearchResult> results = List.of();
        try {
            if (advanced || !keyword.isBlank()) {
                results = searchService.search(advanced ? category : SearchCategory.ALL, keyword,
                        advanced ? searchDescriptions : true, username, advanced, filters);
            }
        } catch (SearchSyntaxException exception) {
            model.addAttribute("searchError", exception.getMessage());
        }

        int pageCount = (int) Math.ceil(results.size() / (double) PAGE_SIZE);
        int currentPage = Math.max(0, Math.min(page, pageCount - 1));
        int start = currentPage * PAGE_SIZE;
        List<SearchResult> pageResults = results.subList(start, Math.min(start + PAGE_SIZE, results.size()));
        model.addAttribute("searchResults", pageResults);
        Map<Long, Image> gameSystemImages = new HashMap<>();
        Map<Long, Image> campaignImages = new HashMap<>();
        for (SearchResult result : pageResults) {
            if (result.gameSystem() != null) {
                Long id = result.gameSystem().getGameSystemId();
                imageService.getGameSystemImage(id).ifPresent(image -> gameSystemImages.put(id, image));
            } else if (result.campaign() != null) {
                Long id = result.campaign().getCampaignId();
                imageService.getImageForCampaign(id).ifPresent(image -> campaignImages.put(id, image));
            }
        }
        model.addAttribute("gameSystemImages", gameSystemImages);
        model.addAttribute("campaignImages", campaignImages);
        model.addAttribute("searchCount", results.size());
        model.addAttribute("searchPage", currentPage);
        model.addAttribute("searchPageCount", pageCount);
        model.addAttribute("searchCategory", category.name());
        model.addAttribute("searchFilters", filters);
        model.addAttribute("openCriteria", filters.containsKey("openCriteria"));
        model.addAttribute("advancedSearch", advanced);
        model.addAttribute("searchKeyword", keyword);
        model.addAttribute("searchDescriptions", searchDescriptions);
        StringBuilder pageLink = new StringBuilder("/search?category=")
                .append(category.name()).append("&keyword=").append(encode(keyword))
                .append("&advanced=").append(advanced).append("&searchDescriptions=").append(searchDescriptions);
        filters.forEach((key, value) -> {
            if ((key.startsWith("row_") || key.startsWith("filter_")) && !value.isBlank()) {
                pageLink.append('&').append(encode(key)).append('=').append(encode(value));
            }
        });
        model.addAttribute("previousSearchUrl", pageLink + "&page=" + (currentPage - 1));
        model.addAttribute("nextSearchUrl", pageLink + "&page=" + (currentPage + 1));
        model.addAttribute("searchCategories", SearchCategory.values());
        model.addAttribute("searchFilterOptions", searchService.getSearchFilterOptions(username));
        return "search/index";
    }
    /**
     * Encodes a search parameter for use in pagination links.
     *
     * @param value parameter value
     * @return URL-encoded value
     */
    private String encode(String value) {

        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
