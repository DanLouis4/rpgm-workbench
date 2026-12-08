package com.danlouis.ttrpgmanager.search;

import com.danlouis.ttrpgmanager.entity.Campaign;
import com.danlouis.ttrpgmanager.entity.Character;
import com.danlouis.ttrpgmanager.entity.GameSystem;

/**
 * Contains only the information required to display a viewable search result.
 *
 * @author Daniel Louis
 */
public record SearchResult(String category, String name, String url,
        GameSystem gameSystem, Campaign campaign, Character character) {

    /**
     * Constructs a result without a gallery record.
     *
     * @param category result module
     * @param name display name
     * @param url profile URL
     */
    public SearchResult(String category, String name, String url) {
        this(category, name, url, null, null, null);
    }
}
