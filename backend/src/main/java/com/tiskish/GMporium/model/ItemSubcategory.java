package com.tiskish.GMporium.model;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the "subcategory" of an item: the finer detail inside its
 * category that decides which paper-doll slot it can go into.
 *
 * WHY TWO LEVELS (CATEGORY + SUBCATEGORY)?
 * ----------------------------------------
 * The category alone is too broad to decide a slot. For example, the
 * category GEAR covers a helmet, a rope, and a set of thieves' tools,
 * but only the helmet belongs on your head. So every item has both:
 *   - category: the big group (WEAPON, POTION, GEAR, TREASURE, ...).
 *     This is what the inventory grid sorts items by.
 *   - subcategory: the finer kind inside that group, which is what
 *     the equipment slots check. A helmet is GEAR with subcategory
 *     HEAD. A shield is GEAR with subcategory SHIELD. A ring is
 *     TREASURE with subcategory RING.
 *
 * A slot only accepts a matching PAIR. The head slot accepts
 * (GEAR, HEAD), but not (GEAR, CHEST) and not
 * (WEAPON, HEAD). The full list of accepted pairs lives in
 * CharacterService, in a table called SLOT_RULES. This file only
 * lists the possible subcategory values.
 *
 * THE VALUES, GROUPED BY WHAT THEY MEAN
 * -------------------------------------
 * - NONE: the item has no slot fit at all. Potions, rope, rations,
 *   and tools are NONE. They live in the backpack and are never worn.
 * - HEAD, SHOULDERS, CHEST, HANDS, WAIST, LEGS, FEET: body slots.
 *   An item with one of these fits the slot of the same name, as long
 *   as its category is also allowed there (GEAR).
 * - CLOTHING: fits the clothes slot, for GEAR items like a robe, an
 *   outfit, or a set of traveler's clothes. It is the outfit layer,
 *   separate from armor: a breastplate is CHEST, a robe is CLOTHING.
 * - NECK: fits the neck slot, for TREASURE items like a holy symbol.
 * - RING: fits either ring slot, for TREASURE items like rings.
 * - MAIN_HAND, OFF_HAND: fits the matching hand, for WEAPON items.
 *   A longsword is MAIN_HAND. A shortsword kept in the off hand is
 *   OFF_HAND.
 * - TWO_HANDED: a weapon held in both hands, like a quarterstaff or
 *   a longbow. It fits the main-hand slot. (Blocking the off hand at
 *   the same time is a deferred rule, not an oversight: see SETUP.md.)
 * - SHIELD: fits the off-hand slot, for GEAR items like a shield.
 *
 * DEFAULT: when an item is created without a subcategory, the service
 * stores NONE, except for a WEAPON with no subcategory, which becomes
 * MAIN_HAND (a weapon with no hand given is assumed to be a main-hand
 * weapon). See CharacterService.addItem() for that rule.
 */
public enum ItemSubcategory {
    NONE,
    HEAD,
    NECK,
    SHOULDERS,
    CHEST,
    HANDS,
    WAIST,
    LEGS,
    FEET,
    CLOTHING,
    RING,
    MAIN_HAND,
    OFF_HAND,
    TWO_HANDED,
    SHIELD
}
