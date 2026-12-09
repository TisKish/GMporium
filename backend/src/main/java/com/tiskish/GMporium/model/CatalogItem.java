package com.tiskish.GMporium.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * One entry in the shared item catalog: a known, standard item, like a
 * longsword or a Potion of Healing, with its description, price, and tags
 * already filled in. This is the "item database" players search when
 * they add an item, instead of typing everything in by hand.
 *
 * HOW IT DIFFERS FROM AN INVENTORY ITEM
 * -------------------------------------
 * An InventoryItem is a thing one character owns: it has a quantity, a
 * character, and a slot it is equipped in. A CatalogItem is a
 * TEMPLATE: it belongs to nobody, has no quantity, and is never
 * equipped. When a player picks one, the backend copies its fields
 * into a brand-new InventoryItem on their character (see
 * CharacterService.addFromCatalog()). Editing a catalog entry never
 * changes items already in inventories, and adding one to your pack
 * never changes the catalog. The two are deliberately separate.
 *
 * THE FIELDS
 * ----------
 * - id: the database's own number for this row. @Id marks it as the
 *   primary key, and @GeneratedValue means Postgres assigns it.
 * - name: the item's name, for example "Longsword". Unique, so the
 *   catalog can never hold two longswords.
 * - category / subcategory: the same pair system as inventory items,
 *   so a catalog sword knows it fits MAIN_HAND when it is copied.
 * - weight: the weight of ONE unit, in pounds.
 * - rarity: COMMON to LEGENDARY, same as inventory items.
 * - description: free text, shown in the search results.
 * - price: the cost in gold pieces, two decimal places. A BigDecimal
 *   on purpose: doubles store numbers approximately, which is fine
 *   for a weight but wrong for money.
 * - tags: short labels like "healing" or "melee". Many-to-many, like
 *   inventory items, but through the catalog_item_tags table, and
 *   reusing the same Tag rows: a catalog Potion of Healing and a
 *   homebrew healing draught both point at the one "healing" tag.
 */
@Entity
@Table(name = "catalog_items")
public class CatalogItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Enumerated(EnumType.STRING)
    private ItemCategory category;

    @Enumerated(EnumType.STRING)
    private ItemSubcategory subcategory;

    @Column(nullable = false)
    private double weight = 0;

    @Enumerated(EnumType.STRING)
    private Rarity rarity;

    // The flavor text (what the item is), and the effect text (what it
    // does in the game). Both are free text, stored as TEXT, and either
    // may be empty (null means "nothing written yet").
    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "effect_text", columnDefinition = "TEXT")
    private String effectText;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    /*
     * MAX CHARGES: HOW MANY USES A COPY STARTS WITH
     * ---------------------------------------------
     * A wand in the catalog holds 7 charges when full, so a copy added
     * to a backpack starts at 7 and runs down from there. NULL means
     * "this item has no charges" (a sword, a rope). The catalog holds
     * only the max: "how many are left" only makes sense on a copy
     * once it is in a backpack, so current charges live on the
     * inventory item, not here.
     */
    private Integer maxCharges;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "catalog_item_tags", joinColumns = @JoinColumn(name = "catalog_item_id"), inverseJoinColumns = @JoinColumn(name = "tag_id"))
    private Set<Tag> tags = new HashSet<>();

    // JPA needs a no-argument constructor. It is protected so only JPA
    // uses it; the rest of the code uses the setters or the constructor
    // below.
    protected CatalogItem() {
    }

    // The constructor SeedData uses: every field in one call, in the
    // same order they appear above. Tags are attached after, with
    // getTags().add(...), because they are a set, not one value.
    public CatalogItem(String name, ItemCategory category, ItemSubcategory subcategory,
            double weight, Rarity rarity, String description, BigDecimal price) {
        this.name = name;
        this.category = category;
        this.subcategory = subcategory;
        this.weight = weight;
        this.rarity = rarity;
        this.description = description;
        this.price = price;
    }

    /*
     * GETTERS AND SETTERS
     * -------------------
     * One pair per field. There is no setter for id: the database
     * assigns it.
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

    public ItemCategory getCategory() {
        return category;
    }

    public void setCategory(ItemCategory category) {
        this.category = category;
    }

    public ItemSubcategory getSubcategory() {
        return subcategory;
    }

    public void setSubcategory(ItemSubcategory subcategory) {
        this.subcategory = subcategory;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public Rarity getRarity() {
        return rarity;
    }

    public void setRarity(Rarity rarity) {
        this.rarity = rarity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEffectText() {
        return effectText;
    }

    public void setEffectText(String effectText) {
        this.effectText = effectText;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Integer getMaxCharges() {
        return maxCharges;
    }

    public void setMaxCharges(Integer maxCharges) {
        this.maxCharges = maxCharges;
    }

    public Set<Tag> getTags() {
        return tags;
    }

    public void setTags(Set<Tag> tags) {
        this.tags = tags;
    }
}
