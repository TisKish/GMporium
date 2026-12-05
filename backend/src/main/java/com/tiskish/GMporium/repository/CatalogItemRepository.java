package com.tiskish.GMporium.repository;

import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.ItemCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * The database tool for the item catalog. It is an interface, not a
 * class: Spring Data JPA reads it and writes the implementation for
 * you, so there is no SQL to write here.
 *
 * JpaRepository<CatalogItem, Long> already gives you the basics for
 * free: save an entry, find one by id, list all entries. The three
 * methods written here by hand are the search, and Spring Data builds
 * each query from the method's name:
 * - findByCategory: every entry in one category, alphabetical.
 * - findByNameContainingIgnoreCase: entries whose name contains the
 *   given words, ignoring upper and lower case ("sword" finds
 *   "Longsword" and "Shortsword").
 * - findByNameContainingIgnoreCaseAndCategory: both at once, so a
 *   search inside the Weapons screen only finds weapons.
 * Every method takes a Pageable, which is just "how many rows, at
 * most": the search asks for 20, so a search for "a" never returns
 * the whole catalog.
 */
public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    List<CatalogItem> findByCategoryOrderByNameAsc(ItemCategory category, Pageable pageable);

    List<CatalogItem> findByNameContainingIgnoreCaseOrderByNameAsc(String name, Pageable pageable);

    List<CatalogItem> findByNameContainingIgnoreCaseAndCategoryOrderByNameAsc(String name,
            ItemCategory category,
            Pageable pageable);
}
