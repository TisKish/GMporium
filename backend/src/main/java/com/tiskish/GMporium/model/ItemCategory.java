package com.tiskish.GMporium.model;

/*
 * THE ELEVEN ITEM CATEGORIES
 * --------------------------
 * Every item has exactly one category, which is what the inventory grid
 * filters on (one tile per category). The list changed on 2026-12-01:
 * the old ARMOR and CONSUMABLE categories are gone. Armor pieces are
 * GEAR now (a chain mail is GEAR + CHEST), and consumables split into
 * POTION and FOOD (a Potion of Healing is POTION + NONE, rations are FOOD
 * + NONE). The category is only half of the equip story: the other half
 * is the subcategory (see ItemSubcategory). A slot accepts a (category,
 * subcategory) pair, not a category alone. For example, the head slot
 * accepts GEAR + HEAD (a helmet) but not GEAR + NONE (a rope). The full
 * pair table is CharacterService.SLOT_RULES.
 */
public enum ItemCategory {
    WEAPON,
    POTION,
    SCROLL,
    FOOD,
    GEAR,
    TOOL,
    KEY,
    TREASURE,
    INGREDIENT,
    COMPONENT,
    MISC
}
