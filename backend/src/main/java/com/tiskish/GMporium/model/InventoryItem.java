package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is one line on a character's inventory list: one item, like a
 * longsword or a healing potion. Each row in the inventory_items
 * database table is one of these objects. It holds the item's name,
 * how many of them there are, what kind of item it is (category +
 * subcategory), how heavy it is, how rare it is, which paper-doll
 * slot it is equipped in (if any), which weapon set it belongs to
 * when that slot is a hand (see equippedSet below), and which character owns it.
 * The fields below are the columns of that table. The getters and
 * setters at the bottom are how other code reads and changes them:
 * getName() reads the name, setName("Axe") changes it, and so on.
 * There is no game logic in this file: the rules about what can be
 * equipped where live in CharacterService, not here.
 */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    /*
     * THE ITEM'S IDENTITY AND BASIC FACTS
     * -----------------------------------
     * - id: the database's own number for this item row. @Id marks it
     *   as the primary key, and @GeneratedValue means the database
     *   assigns the number itself when the row is saved. You never set
     *   this by hand, and two items never share one.
     * - name: what the item is called, for example "Longsword". Shown
     *   on the item card and in the detail sheet.
     * - quantity: how many of this item are in the stack. It starts at
     *   1. A stack of 20 arrows has quantity 20. Using a consumable
     *   drops this by 1, and the stack disappears at 0.
     * - notes: free text, for example "2d4+2" on a healing potion or
     *   "+2 AC" on a shield. May be empty (null means "no notes").
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private int quantity = 1;
    private String notes;

    /** BG3 filter category. Defaults to MISC when the client omits it. */
    @Enumerated(EnumType.STRING)
    private ItemCategory category = ItemCategory.MISC;

    /*
     * SUBCATEGORY: THE FINER KIND INSIDE THE CATEGORY
     * -----------------------------------------------
     * This is what decides which paper-doll slot the item can go into,
     * together with the category above. A helmet is GEAR + HEAD, a
     * shield is GEAR + SHIELD, a ring is TREASURE + RING. Items that
     * are never worn (potions, rope) are NONE. The full list of values
     * is in ItemSubcategory.java, and the list of which (category,
     * subcategory) pairs each slot accepts is in CharacterService
     * (the SLOT_RULES table). Stored as text in the database
     * (@Enumerated STRING), so the stored value stays readable.
     */
    @Enumerated(EnumType.STRING)
    private ItemSubcategory subcategory = ItemSubcategory.NONE;

    /** Weight of ONE unit, in pounds. Total = weight x quantity. */
    private double weight = 0;

    /*
     * DESCRIPTION: WHAT THE ITEM IS (FLAVOR TEXT)
     * -------------------------------------------
     * A free-text description, shown when you tap the item in the app
     * (for example, "A red liquid in a small glass vial"). This is the
     * flavor text: what the item is and what it looks like. The rules
     * about what it DOES live in effectText below, so the two never
     * blur into one wall of text. Stored as TEXT in the database, not
     * VARCHAR, because a description has no sensible length limit. May
     * be empty (null means "no description yet"), and the frontend
     * hides the section when there is nothing to show.
     */
    @Column(columnDefinition = "TEXT")
    private String description;

    /*
     * EFFECT TEXT: WHAT THE ITEM DOES (THE RULES)
     * -------------------------------------------
     * The in-game effects, in plain words (for example, "Restores
     * 2d4+2 hit points when drunk" or "+2 AC while held"). Shown on
     * the detail sheet under its own "Effects" heading, separate from
     * the flavor text above, so a long description never turns into
     * one unreadable wall. May be empty (null means "no effects
     * written yet"), and the frontend hides the section then. A
     * catalog item's effect text is copied into the inventory item
     * together with its description when a player adds it.
     */
    @Column(name = "effect_text", columnDefinition = "TEXT")
    private String effectText;

    /*
     * PRICE: WHAT THE ITEM COSTS, IN GOLD PIECES
     * -----------------------------------------
     * Stored as a decimal with two places (DECIMAL(10,2) in the
     * database), so 0.5 gp for a ration is exact and 50 gp for a
     * healing potion is exact. A BigDecimal is used instead of a double
     * on purpose: doubles store numbers approximately (0.1 + 0.2 is not
     * quite 0.3 in a double), which is fine for a weight but wrong for
     * money. May be empty (null means "price unknown"), and the
     * frontend shows a dash instead of a number then.
     */
    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    /*
     * CHARGES: LIMITED USES (WANDS, STAVES, AND THE LIKE)
     * --------------------------------------------------
     * Some items hold a fixed number of uses that run down one at a
     * time: a wand with 7 charges is spent down to 0 and refilled
     * later, while its quantity (how many wands) never changes. Two
     * numbers hold that:
     *   - maxCharges: how many charges the item holds when full. NULL
     *     means "this item has no charges at all" (a sword, a rope),
     *     so most items simply leave it empty.
     *   - currentCharges: how many are left right now. NULL alongside
     *     a NULL max; otherwise a number from 0 up to maxCharges.
     * The numbers are Integers (whole numbers that may be null), not
     * ints, exactly because "no charges" has to be representable.
     * Spending one is useCharge() in CharacterService; refilling to
     * full is refillCharges(). Neither touches the quantity.
     */
    private Integer maxCharges;
    private Integer currentCharges;

    /*
     * TAGS: SHORT LABELS ON THE ITEM
     * ------------------------------
     * Labels like "healing", "magical", or "cursed", shown as chips
     * when you tap the item. The link is many-to-many: one item can
     * have many tags, and one tag can belong to many items. The pairs
     * live in the inventory_item_tags table (see Tag.java). FetchType
     * EAGER means the tags are loaded together with the item, not
     * later: the detail sheet always shows them, and tag sets are
     * tiny, so loading them up front costs nothing. The set is a
     * HashSet, so the same tag can never appear twice on one item.
     */
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "inventory_item_tags",
            joinColumns = @JoinColumn(name = "item_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id"))
    private Set<Tag> tags = new HashSet<>();

    /** Diablo-style rarity color. Presentational only, no rules hang off it. */
    @Enumerated(EnumType.STRING)
    private Rarity rarity = Rarity.COMMON;

    /**
     * Paper-doll slot this item occupies, or null when it sits in the
     * backpack. Non-null is exactly what "equipped" means — there is no
     * separate boolean to drift out of sync with it.
     */
    @Enumerated(EnumType.STRING)
    private EquipmentSlot equippedSlot;

    /*
     * WEAPON SET: WHICH OF THE TWO WEAPON SETS THIS ITEM IS IN
     * --------------------------------------------------------
     * Diablo-style: every character has two weapon sets, Set I and
     * Set II. This number says which set this item belongs to, 1 or 2.
     * It only means something for weapons in a hand slot (MAIN_HAND
     * or OFF_HAND). Armor has no sets, so a helmet leaves this empty
     * (null), and a backpack item leaves it empty too, because it is
     * not equipped at all. Unequipping clears this together with the
     * slot above, so an item never claims a set it is not in.
     * Stored as a plain number in the database (equipped_set). The
     * character's activeWeaponSet says which set the paper doll is
     * currently showing; the other set stays equipped, just hidden
     * until you switch back.
     */
    private Integer equippedSet;

    /*
     * ATTUNEMENT SLOT: WHICH OF THE THREE ATTUNEMENT SLOTS THIS ITEM OCCUPIES
     * -----------------------------------------------------------------------
     * D&D attunement: a character may be attuned to at most 3 items at
     * once. This number says which slot this item holds, 1, 2, or 3;
     * null means "not attuned". It is independent of equipping: an
     * attuned item may sit in the backpack or be worn, and equipping
     * or unequipping never touches it. Only an item carrying the
     * "attunement" tag may be attuned (the service checks), and the
     * service refuses a fourth attunement and picks the first free
     * slot. Unattuning clears this back to null.
     */
    private Integer attunedSlot;

    /*
     * WHO OWNS THIS ITEM
     * ------------------
     * Every item belongs to exactly one character. @ManyToOne means
     * "many items point at one character", and @JoinColumn says the
     * link is stored in a character_id column on this item's row.
     * @JsonBackReference stops Jackson (the JSON writer) from looping
     * forever: a character lists its items, and each item points back
     * at its character, so without this the writer would go
     * character -> items -> character -> items... forever. With it,
     * the back-link is left out of the JSON the frontend receives.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    @JsonBackReference
    private PlayerCharacter character;

    /*
     * GETTERS AND SETTERS
     * -------------------
     * One pair per field above: a getter reads the field, a setter
     * changes it. They look repetitive, and they are: that is the
     * point. Other code never touches the fields directly; it always
     * goes through these, so the field names can change without
     * breaking every caller. isEquipped() is the only one with logic
     * in it, and it is one line: an item counts as equipped exactly
     * when its equippedSlot is set (not null).
     */
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public ItemCategory getCategory() { return category; }
    public void setCategory(ItemCategory category) { this.category = category; }

    public ItemSubcategory getSubcategory() { return subcategory; }
    public void setSubcategory(ItemSubcategory subcategory) { this.subcategory = subcategory; }

    public double getWeight() { return weight; }
    public void setWeight(double weight) { this.weight = weight; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getEffectText() { return effectText; }
    public void setEffectText(String effectText) { this.effectText = effectText; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public Integer getMaxCharges() { return maxCharges; }
    public void setMaxCharges(Integer maxCharges) { this.maxCharges = maxCharges; }

    public Integer getCurrentCharges() { return currentCharges; }
    public void setCurrentCharges(Integer currentCharges) { this.currentCharges = currentCharges; }

    public Set<Tag> getTags() { return tags; }
    public void setTags(Set<Tag> tags) { this.tags = tags; }

    public Rarity getRarity() { return rarity; }
    public void setRarity(Rarity rarity) { this.rarity = rarity; }

    public EquipmentSlot getEquippedSlot() { return equippedSlot; }
    public void setEquippedSlot(EquipmentSlot equippedSlot) { this.equippedSlot = equippedSlot; }

    public Integer getEquippedSet() { return equippedSet; }
    public void setEquippedSet(Integer equippedSet) { this.equippedSet = equippedSet; }

    public Integer getAttunedSlot() { return attunedSlot; }
    public void setAttunedSlot(Integer attunedSlot) { this.attunedSlot = attunedSlot; }

    /** Convenience for the frontend: equipped means "has a slot". */
    public boolean isEquipped() { return equippedSlot != null; }

    public PlayerCharacter getCharacter() { return character; }
    public void setCharacter(PlayerCharacter character) { this.character = character; }
}
