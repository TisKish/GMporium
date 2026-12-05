package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.repository.CatalogItemRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * The catalog endpoints: the "item database" the Add Item screen
 * searches. Two reads, no writes: the catalog is seeded, not edited
 * from the app.
 *
 * THE ENDPOINTS
 * -------------
 * - GET /api/catalog/search?q=sword&category=WEAPON
 *   The search. Both parameters are optional: leave the words out and
 *   you get the whole category to browse (up to 20, alphabetical);
 *   leave the category out and you search every category. The frontend
 *   passes the current category, so searching inside Weapons only
 *   finds weapons. Any logged-in user can search: the catalog is
 *   shared, and searching it never touches anyone's character.
 * - GET /api/catalog/{id}
 *   One entry by its id, with its description, price, and tags.
 *
 * THE 20-ROW LIMIT
 * ----------------
 * Every search returns at most 20 rows. That is deliberate: a search
 * for "a" matches most of the catalog, and sending all of it to a
 * phone on every keystroke would be slow. Twenty is plenty to pick
 * from, and typing one more letter narrows it further.
 */
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final CatalogItemRepository catalog;

    // Spring hands us the catalog repository when this controller is created.
    public CatalogController(CatalogItemRepository catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/search")
    public List<CatalogItem> search(@RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "category", required = false) ItemCategory category) {
        String words = query == null ? "" : query.trim();
        if (category != null && !words.isEmpty()) {
            return catalog.findByNameContainingIgnoreCaseAndCategoryOrderByNameAsc(
                    words, category, PageRequest.of(0, 20));
        }
        if (category != null) {
            return catalog.findByCategoryOrderByNameAsc(category, PageRequest.of(0, 20));
        }
        if (!words.isEmpty()) {
            return catalog.findByNameContainingIgnoreCaseOrderByNameAsc(words, PageRequest.of(0, 20));
        }
        return catalog.findAll(PageRequest.of(0, 20)).getContent();
    }

    @GetMapping("/{id}")
    public CatalogItem one(@PathVariable("id") Long id) {
        return catalog.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No catalog item: " + id));
    }
}
