package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * One tag: a short label stuck on an item, like "healing", "magical",
 * or "cursed". Tags live in their own table (the tags table) instead of
 * being typed into each item, because many items can share one tag: two
 * different Potion of Healings both point at the same "healing" row, so
 * renaming a tag later means changing one row, not every item.
 *
 * HOW TAGS CONNECT TO ITEMS
 * -------------------------
 * The link is many-to-many: one item can have many tags, and one tag
 * can belong to many items. That link lives in a third table,
 * inventory_item_tags, which holds pairs of ids (an item id and a tag
 * id). You never write to that table by hand: InventoryItem's tags
 * field owns the link, and saving an item saves its links with it.
 *
 * THE FIELDS
 * ----------
 * - id: the database's own number for this row. @Id marks it as the
 *   primary key, and @GeneratedValue means Postgres assigns it.
 * - name: the tag text, for example "healing". Unique, and always
 *   stored lowercase (CharacterService lowercases tag names before
 *   saving), so "Healing" and "healing" can never become two tags.
 * - items: the items carrying this tag. This is the back side of the
 *   link, mapped by the tags field on InventoryItem. It is here so JPA
 *   knows the two sides belong together; the app itself reads tags
 *   from the item side, not from here.
 */
@Entity
@Table(name = "tags")
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    // @JsonIgnore stops Jackson (the JSON writer) from looping forever:
    // an item lists its tags, and each tag points back at its items, so
    // without this the writer would go item -> tags -> items -> tags...
    // forever. The frontend reads tags from the item side, never from here.
    @JsonIgnore
    @ManyToMany(mappedBy = "tags")
    private Set<InventoryItem> items = new HashSet<>();

    // JPA needs a no-argument constructor. It is protected so only JPA
    // uses it; the rest of the code uses the one below.
    protected Tag() {
    }

    // The constructor the rest of the code uses: give it the tag name,
    // already lowercased and trimmed (CharacterService does that).
    public Tag(String name) {
        this.name = name;
    }

    /*
     * GETTERS AND SETTERS
     * -------------------
     * One pair per field. There is no setter for id: the database
     * assigns it. The items set has a getter only: items are attached
     * to tags from the item side, never from here.
     */
    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Set<InventoryItem> getItems() {
        return items;
    }
}
