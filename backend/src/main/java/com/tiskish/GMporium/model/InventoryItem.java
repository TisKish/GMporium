package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is one line on a character's inventory list: one item, like a
 * longsword or a healing potion. Each row in the inventory_items
 * database table is one of these objects. It holds the item's name,
 * how many of them there are, what kind of item it is (category +
 * subcategory), how heavy it is, how rare it is, which paper-doll
 * slot it is equipped in (if any), and which character owns it.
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
     * as the primary key, and @GeneratedValue means the database
     * assigns the number itself when the row is saved. You never set
     * this by hand, and two items never share one.
     * - name: what the item is called, for example "Longsword". Shown
     * on the item card and in the detail sheet.
     * - quantity: how many of this item are in the stack. It starts at
     * 1. A stack of 20 arrows has quantity 20. Using a consumable
     * drops this by 1, and the stack disappears at 0.
     * - notes: free text, for example "2d4+2" on a healing potion or
     * "+2 AC" on a shield. May be empty (null means "no notes").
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
     * shield is ARMOR + SHIELD, a ring is TREASURE + RING. Items that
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
     * WHO OWNS THIS ITEM
     * ------------------
     * Every item belongs to exactly one character. @ManyToOne means
     * "many items point at one character", and @JoinColumn says the
     * link is stored in a character_id column on this item's row.
     * 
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
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

    public EquipmentSlot getEquippedSlot() {
        return equippedSlot;
    }

    public void setEquippedSlot(EquipmentSlot equippedSlot) {
        this.equippedSlot = equippedSlot;
    }

    /** Convenience for the frontend: equipped means "has a slot". */
    public boolean isEquipped() {
        return equippedSlot != null;
    }

    public PlayerCharacter getCharacter() {
        return character;
    }

    public void setCharacter(PlayerCharacter character) {
        this.character = character;
    }
}
