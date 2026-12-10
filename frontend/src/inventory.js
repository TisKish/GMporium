/*
 * THE ICONS FOR THE CATEGORY TILES
 * --------------------------------
 * Each category gets one Ionicon, imported by name from the "ionicons"
 * package that is already installed. The names below are the icon
 * objects themselves (not pictures): CategoryGrid.jsx hands one to
 * <IonIcon>, which draws it. Every name here was checked against the
 * installed ionicons version, so none of them is a guess.
 */
import {
  bag,
  cube,
  diamond,
  documentText,
  ellipsisHorizontal,
  flask,
  flash,
  hammer,
  key,
  leaf,
  restaurant,
} from "ionicons/icons";

// React's element builders, used by formatText() below to turn marked-up
// text into real on-screen elements (bold, italic, line breaks) without
// ever injecting raw HTML.
import { createElement, Fragment } from "react";

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This file holds the shared lists, labels, and slot rules for
 * inventory and equipment, in one place, so every screen uses the
 * same words and the same rules. It has no screen of its own and no
 * backend calls. It is just data plus two tiny helper functions.
 *
 * THE TWO LEVELS OF AN ITEM
 * --------------------------
 * Every item has a category AND a subcategory:
 * - CATEGORIES: the seven big groups, in the order they appear on the
 *   category grid. These words must match the backend exactly (the
 *   ItemCategory enum in Java), because the backend sends items with a
 *   category like "WEAPON" and the frontend sorts by that word.
 * - SUBCATEGORIES: the finer kind inside a category. A helmet is GEAR
 *   with subcategory HEAD. A shield is GEAR with subcategory SHIELD.
 *   A ring is TREASURE with subcategory RING. Potions and rope are
 *   NONE, which means "never worn". These words must also match the
 *   backend exactly (the ItemSubcategory enum in Java).
 * - CATEGORY_LABELS / SUBCATEGORY_LABELS: the friendly names shown on
 *   screen ("Weapons" instead of "WEAPON", "Head" instead of "HEAD").
 * - RARITIES: the five rarity levels, for the add-item form.
 * - SLOT_LABELS: the friendly name for each paper-doll slot
 *   ("Main Hand" instead of "MAIN_HAND").
 *
 * THE SLOT RULES (THE IMPORTANT PART)
 * -----------------------------------
 * SLOT_RULES says which (category, subcategory) pairs each paper-doll
 * slot accepts. Read one line as a sentence: "the HEAD slot accepts
 * GEAR + HEAD". That is the helmet example: a GEAR helmet with
 * subcategory HEAD fits, a GEAR rope with subcategory NONE does not,
 * and a WEAPON sword does not either. One more rule, the
 * dual-wielding rule (added 2026-12-05): any one-handed weapon,
 * WEAPON + MAIN_HAND, also fits OFF_HAND, so a dagger can go in
 * either hand. A two-handed weapon, WEAPON + TWO_HANDED, still fits
 * only MAIN_HAND.
 * This table MIRRORS the server's SLOT_RULES in CharacterService.
 * It is only used here to decide what the slot picker offers and what
 * the equip dropdown lists. The server still enforces the real rule,
 * so if this copy ever goes stale the server rejects the bad equip
 * with an error instead of breaking anything.
 *
 * THE TWO HELPERS
 * ---------------
 * - canEquip(item, slot): true if this item's (category, subcategory)
 *   pair is in the slot's accepted list. Used by the paper doll to
 *   decide which backpack items to offer for a slot.
 * - slotsFor(item, character): every slot this item could go into,
 *   for this character. Used by the item detail sheet to fill in the
 *   equip dropdown. An item with no fitting slot (a potion) gets an
 *   empty list, so no Equip button appears for it. The character
 *   matters because a blocked off hand (a two-handed weapon in the
 *   main hand) never appears, even for an item that would fit it.
 * - sortedTags(tags): the item's tags in alphabetical order. Used
 *   everywhere tags are shown, so the same item always shows its tags
 *   in the same order instead of the backend's storage order.
 * - SUBCATEGORIES_BY_CATEGORY: which subcategories the add-item form
 *   offers for each category, so you are not offered HEAD for a potion.
 */

export const CATEGORIES = [
  "WEAPON",
  "POTION",
  "SCROLL",
  "FOOD",
  "GEAR",
  "TOOL",
  "KEY",
  "TREASURE",
  "INGREDIENT",
  "COMPONENT",
  "MISC",
];

export const CATEGORY_LABELS = {
  WEAPON: "Weapons",
  POTION: "Potions",
  SCROLL: "Scrolls",
  FOOD: "Food",
  GEAR: "Gear",
  TOOL: "Tools",
  KEY: "Key Items",
  TREASURE: "Treasure",
  INGREDIENT: "Ingredients",
  COMPONENT: "Components",
  MISC: "Misc",
};

/*
 * CATEGORY_ICONS: THE PICTURE FOR EACH TILE
 * ----------------------------------------
 * One Ionicon per category, chosen to read at a glance on a small tile:
 * - WEAPON: flash (a lightning bolt). Ionicons has no sword, so the
 *   bolt stands in for "weapon" the way a crossed-swords emoji would.
 * - POTION: flask, the classic potion bottle.
 * - SCROLL: document-text, a rolled-up written page.
 * - FOOD: restaurant, a fork and knife.
 * - GEAR: bag, a backpack, for ropes, torches, and adventuring gear.
 * - TOOL: hammer, for thieves' tools and kits.
 * - KEY: key, literally a key.
 * - TREASURE: diamond, a cut gem.
 * - INGREDIENT: leaf, a sprig, for herbs and alchemy ingredients.
 * - COMPONENT: cube, a small solid piece, for spell components.
 * - MISC: ellipsis-horizontal, three dots, for "everything else".
 * To change an icon, swap the name here for any other Ionicon name
 * (for example, "restaurant" to "pizza" for food). The tile code in
 * CategoryGrid.jsx does not change: it just looks the icon up here.
 */
export const CATEGORY_ICONS = {
  WEAPON: flash,
  POTION: flask,
  SCROLL: documentText,
  FOOD: restaurant,
  GEAR: bag,
  TOOL: hammer,
  KEY: key,
  TREASURE: diamond,
  INGREDIENT: leaf,
  COMPONENT: cube,
  MISC: ellipsisHorizontal,
};

export const SUBCATEGORIES = [
  "NONE",
  "HEAD",
  "NECK",
  "SHOULDERS",
  "CHEST",
  "HANDS",
  "WAIST",
  "LEGS",
  "FEET",
  "CLOTHING",
  "RING",
  "MAIN_HAND",
  "OFF_HAND",
  "TWO_HANDED",
  "SHIELD",
];

export const SUBCATEGORY_LABELS = {
  NONE: "None (not worn)",
  HEAD: "Head",
  NECK: "Neck",
  SHOULDERS: "Shoulders",
  CHEST: "Chest",
  HANDS: "Hands",
  WAIST: "Waist",
  LEGS: "Legs",
  FEET: "Feet",
  CLOTHING: "Clothing",
  RING: "Ring",
  MAIN_HAND: "Main hand",
  OFF_HAND: "Off hand",
  TWO_HANDED: "Two-handed",
  SHIELD: "Shield",
};

// Which subcategories make sense for each category in the add-item form.
// A weapon is held in a hand, armor and gear are worn on the body, a
// treasure is worn as jewelry, and consumables, tools, and misc are
// never worn, so they only get NONE.
export const SUBCATEGORIES_BY_CATEGORY = {
  WEAPON: ["MAIN_HAND", "OFF_HAND", "TWO_HANDED"],
  POTION: ["NONE"],
  SCROLL: ["NONE"],
  FOOD: ["NONE"],
  GEAR: ["HEAD", "SHOULDERS", "CHEST", "CLOTHING", "HANDS", "WAIST", "LEGS", "FEET", "NONE"],
  TOOL: ["NONE"],
  KEY: ["NONE"],
  TREASURE: ["NECK", "RING"],
  INGREDIENT: ["NONE"],
  COMPONENT: ["NONE"],
  MISC: ["NONE"],
};

export const RARITIES = ["COMMON", "UNCOMMON", "RARE", "VERY_RARE", "LEGENDARY"];

export const SLOT_LABELS = {
  HEAD: "Head",
  NECK: "Neck",
  SHOULDERS: "Shoulders",
  CHEST: "Chest",
  HANDS: "Hands",
  WAIST: "Waist",
  LEGS: "Legs",
  FEET: "Feet",
  CLOTHES: "Clothes",
  RING_1: "Ring",
  RING_2: "Ring",
  MAIN_HAND: "Main Hand",
  OFF_HAND: "Off Hand",
};

// The slots, in paper-doll order (top to bottom, left to right).
export const SLOTS = [
  "HEAD",
  "NECK",
  "SHOULDERS",
  "CHEST",
  "HANDS",
  "WAIST",
  "LEGS",
  "FEET",
  "CLOTHES",
  "RING_1",
  "RING_2",
  "MAIN_HAND",
  "OFF_HAND",
];

// Each slot lists the (category, subcategory) pairs it accepts, as
// short "CATEGORY/SUBCATEGORY" strings. This is the frontend mirror of
// CharacterService.SLOT_RULES on the backend.
export const SLOT_RULES = {
  HEAD: ["GEAR/HEAD"],
  NECK: ["TREASURE/NECK"],
  SHOULDERS: ["GEAR/SHOULDERS"],
  CHEST: ["GEAR/CHEST"],
  HANDS: ["GEAR/HANDS"],
  WAIST: ["GEAR/WAIST"],
  LEGS: ["GEAR/LEGS"],
  FEET: ["GEAR/FEET"],
  CLOTHES: ["GEAR/CLOTHING"],
  RING_1: ["TREASURE/RING"],
  RING_2: ["TREASURE/RING"],
  MAIN_HAND: ["WEAPON/MAIN_HAND", "WEAPON/TWO_HANDED"],
  OFF_HAND: ["WEAPON/MAIN_HAND", "WEAPON/OFF_HAND", "GEAR/SHIELD"],
};

// True if this item's (category, subcategory) pair is accepted by this slot.
// An item with no subcategory stored (older data) is treated as NONE.
export function canEquip(item, slot) {
  const pair = `${item.category}/${item.subcategory || "NONE"}`;
  if (!(SLOT_RULES[slot] || []).includes(pair)) return false;
  // THE DUAL-WIELDING RULE (added 2026-12-05): a weapon in the off
  // hand must have the "light" tag. That is the D&D rule that only
  // light weapons can be dual-wielded: a dagger can go in either
  // hand, but a longsword cannot go in the off hand. Shields are
  // GEAR, not a weapon, so they are not affected. Tag names are
  // compared without caring about upper or lower case, because a tag
  // typed in by hand is not always lower case. Tags here may be
  // objects ({id, name}) or plain strings, so both shapes are handled.
  if (slot === "OFF_HAND" && item.category === "WEAPON") {
    const tags = item.tags || [];
    return tags.some((t) => {
      const name = typeof t === "string" ? t : t?.name;
      return typeof name === "string" && name.toLowerCase() === "light";
    });
  }
  return true;
}

// The two hand slots are the only ones with weapon sets: each holds
// one weapon per set (Set I and Set II). Every other slot holds one
// item, shared across both sets.
export const WEAPON_SLOTS = ["MAIN_HAND", "OFF_HAND"];

// The item shown in one doll slot. For armor the answer is simple:
// the item equipped in that slot, if any. For a hand slot it must
// also belong to the ACTIVE weapon set: Set II's sword stays hidden
// while Set I is active, even though it is still equipped. An item
// with no set recorded (older data) counts as Set I, the default.
export function equippedInSlot(items, slot, activeWeaponSet) {
  return (
    items.find((i) => {
      if (i.equippedSlot !== slot) return false;
      if (!WEAPON_SLOTS.includes(slot)) return true;
      return (i.equippedSet ?? 1) === activeWeaponSet;
    }) ?? null
  );
}

// Is the off hand blocked for this character? It is blocked exactly
// when the ACTIVE weapon set's main hand holds a two-handed weapon:
// a greatsword needs both hands. The block follows the active set, so
// Set II's greatsword does not block Set I's off hand, and
// unequipping the two-hander unblocks it again. Used by slotsFor()
// below and by the paper doll, which shows the off hand as Blocked
// instead of Empty. The backend enforces the same rule in
// CharacterService.equipItem(); this is only the display mirror.
export function isOffHandBlocked(character) {
  if (!character) return false;
  const mainHand = equippedInSlot(
    character.items ?? [],
    "MAIN_HAND",
    character.activeWeaponSet ?? 1
  );
  return mainHand != null && mainHand.subcategory === "TWO_HANDED";
}

// Every slot this item could go into, in doll order. Empty when the
// item is never worn (for example, a potion). The character matters
// too: while a two-handed weapon is held in the main hand, the off
// hand is blocked, so it never appears here even for an item that
// would otherwise fit it (a light dagger, a shield).
export function slotsFor(item, character) {
  return SLOTS.filter(
    (slot) =>
      canEquip(item, slot) &&
      !(slot === "OFF_HAND" && isOffHandBlocked(character))
  );
}

/*
 * sortedTags(tags): THE TAGS IN ALPHABETICAL ORDER
 * ------------------------------------------------
 * The backend stores an item's tags in a set, and a set has no fixed
 * order: the same item could show "healing, magical" on one visit and
 * "magical, healing" on the next, which looks messy and makes tags
 * hard to scan. Sorting them here, every time they are shown, gives
 * every item one stable order. It returns a NEW array (the [...] copy)
 * so the original list is never rearranged in place, and it tolerates
 * a missing or empty list by returning an empty array.
 */
export function sortedTags(tags) {
  if (!tags || tags.length === 0) return [];
  return [...tags].sort((a, b) => a.name.localeCompare(b.name));
}

/*
 * hasCharges(item): DOES THIS ITEM HOLD CHARGES?
 * ----------------------------------------------
 * An item holds charges when it has a max charge count (maxCharges
 * is a number, not null): a wand with 7 charges, a staff with 10.
 * Most items have no max, so this is false for them, and the charges
 * parts of the screen stay hidden. Used by the charges summary on the
 * category grid and by both detail sheets.
 */
export function hasCharges(item) {
  return item != null && item.maxCharges !== null && item.maxCharges !== undefined;
}

/*
 * formatPrice(price): HOW A PRICE IS SHOWN
 * ----------------------------------------
 * Prices are stored in gold pieces (a number like 50, or 0.5 for a
 * ration). This turns one into the text on screen: "50 gp". A missing
 * price (null, when nobody entered one) shows as an em dash, so "no
 * price" never looks like "free".
 */
export function formatPrice(price) {
  if (price === null || price === undefined || price === "") return "\u2014";
  return `${price} gp`;
}

/*
 * countOwned(character, itemName): HOW MANY OF ONE ITEM YOU OWN
 * -------------------------------------------------------------
 * Adds up every stack with that exact name. Recipes match
 * ingredients by name, so this is how the crafting screen works
 * out "I have 3 Mandrake Root" even when the roots sit in two
 * stacks. The name must match exactly, including capital letters.
 * A missing character or a missing item gives 0, never an error.
 */
export function countOwned(character, itemName) {
  if (!character || !character.items) return 0;
  return character.items
    .filter((i) => i.name === itemName)
    .reduce((n, i) => n + (i.quantity || 0), 0);
}

/*
 * maxCraftable(recipe, character): HOW MANY TIMES YOU CAN CRAFT THIS
 * --------------------------------------------------------------------
 * The most copies of a recipe you can afford right now. The limit is
 * the smallest, over all ingredients, of owned divided by needed per
 * craft, rounded down (3 roots / 2 per potion = 1 potion). Zero when
 * any ingredient is missing. The crafting screen uses this for the
 * quantity stepper's top end and for the "you can craft x3" hint,
 * and the backend checks the same thing again before it takes
 * anything. Gold is not part of this: the table handles gold in
 * person, so crafting only ever costs ingredients.
 */
export function maxCraftable(recipe, character) {
  if (!recipe || !recipe.ingredients || recipe.ingredients.length === 0) return 0;
  let max = Infinity;
  for (const ing of recipe.ingredients) {
    const owned = countOwned(character, ing.itemName);
    max = Math.min(max, Math.floor(owned / ing.quantity));
  }
  return max === Infinity ? 0 : max;
}

/*
 * canCraft(recipe, character, quantity): CAN YOU CRAFT THIS MANY?
 * ----------------------------------------------------------------
 * True when the quantity is at least 1 and no more than what
 * maxCraftable() says you can afford. The crafting screen uses this
 * to enable or disable the Craft button: a batch you cannot afford
 * stays greyed out instead of failing after you tap it.
 */
export function canCraft(recipe, character, quantity) {
  return quantity >= 1 && quantity <= maxCraftable(recipe, character);
}

/*
 * artisanTools(character): THE ARTISAN TOOLS THIS CHARACTER OWNS
 * -------------------------------------------------------------
 * The inventory items carrying the "artisan tool" tag, one entry per
 * tool name (two stacks of the same tool make one tile, not two).
 * The crafting screen's grid is built from this list: each tile is a
 * tool, and tapping it shows that tool's recipes. The tag check
 * ignores case, though tags are stored lowercase. An item with no
 * tags is never a tool, and a missing character gives an empty list,
 * never an error. Note the tag is the whole rule here: a tool without
 * the tag never gets a tile, even when a recipe names it.
 */
export function artisanTools(character) {
  if (!character || !character.items) return [];
  const seen = new Set();
  const tools = [];
  for (const item of character.items) {
    if (seen.has(item.name)) continue;
    const tagged = (item.tags || []).some(
      (t) => t.name && t.name.toLowerCase() === "artisan tool"
    );
    if (tagged) {
      seen.add(item.name);
      tools.push(item);
    }
  }
  return tools;
}

/*
 * MAX_ATTUNED_ITEMS: HOW MANY ITEMS A CHARACTER MAY BE ATTUNED TO
 * ---------------------------------------------------------------
 * D&D says 3. The equipment screen shows this many attunement slots,
 * and the backend refuses a fourth attunement. Change it here and on
 * the backend together (CharacterService.MAX_ATTUNED_ITEMS), or the
 * two sides will disagree about the limit.
 */
export const MAX_ATTUNED_ITEMS = 3;

/*
 * hasAttunementTag(item): MAY THIS ITEM BE ATTUNED TO?
 * ----------------------------------------------------
 * True when the item carries the "attunement" tag. The check ignores
 * case, though tags are stored lowercase. Only such items get an
 * Attune button on their detail sheet; the backend checks the same
 * thing again before it attunes anything.
 */
export function hasAttunementTag(item) {
  return (item.tags || []).some(
    (t) => t.name && t.name.toLowerCase() === "attunement"
  );
}

/*
 * attunedItems(character): THE ITEMS THIS CHARACTER IS ATTUNED TO
 * --------------------------------------------------------------
 * The inventory items with an attunement slot filled in, in slot
 * order (slot 1 first). The equipment screen's attunement window
 * and its "N / 3 attuned" count are built from this list.
 */
export function attunedItems(character) {
  if (!character || !character.items) return [];
  return character.items
    .filter((item) => item.attunedSlot !== null && item.attunedSlot !== undefined)
    .sort((a, b) => a.attunedSlot - b.attunedSlot);
}

/*
 * attunedInSlot(character, slot): THE ITEM IN ONE ATTUNEMENT SLOT
 * --------------------------------------------------------------
 * The item attuned to the given slot (1, 2, or 3), or null when the
 * slot is empty. The attunement window calls this once per slot, so
 * each of the three boxes knows what to show.
 */
export function attunedInSlot(character, slot) {
  if (!character || !character.items) return null;
  return (
    character.items.find((item) => item.attunedSlot === slot) || null
  );
}

// A short, readable description of what a slot accepts, for the slot
// picker ("Accepts: GEAR Head"). Shown so the rule is
// visible instead of hidden.
export function slotAcceptsText(slot) {
  return (SLOT_RULES[slot] || [])
    .map((pair) => {
      const [cat, sub] = pair.split("/");
      return `${CATEGORY_LABELS[cat]} ${SUBCATEGORY_LABELS[sub]}`;
    })
    .join(", ");
}

/*
 * formatText(text): LITE TEXT FORMATTING FOR DESCRIPTIONS
 * ------------------------------------------------------
 * Item descriptions and effects are plain text in the database, but
 * one flat block of text is hard to read. This lets a little markup
 * through, typed straight into the text in DBeaver or the homebrew
 * form:
 *   - a blank line starts a new paragraph
 *   - a single line break stays a line break inside the paragraph
 *   - **double stars** make bold, *single stars* make italic
 * Example text: "A red liquid in a small glass vial.\n\n**Drink:**
 * restores *2d4+2* hit points." shows as two paragraphs, with
 * "Drink:" bold and "2d4+2" italic.
 *
 * SAFETY: it never injects raw HTML. The text is split into pieces
 * first (parseInline() below), and each piece becomes a real React
 * element built with createElement(). A "<" typed in the text is
 * shown as a "<", never treated as a tag, so nobody can sneak markup
 * into the app through an item description.
 *
 * It returns an array of <p> elements (one per paragraph), or null
 * for empty text, so the callers use it as
 * {item.description && formatText(item.description)}.
 */
export function formatText(text) {
  if (!text) return null;
  // Windows line endings (\r\n, what DBeaver on Windows stores) are
  // normalized to plain \n first, so the splitting below works the
  // same no matter where the text was typed.
  const clean = String(text).replace(/\r\n?/g, "\n");
  const paragraphs = clean.split(/\n\s*\n/).filter((p) => p !== "");
  return paragraphs.map((para, pi) =>
    createElement(
      "p",
      { key: `p${pi}` },
      // Inside one paragraph, single line breaks become <br />.
      para.split("\n").flatMap((line, li) =>
        li === 0 ? parseInline(line, `p${pi}l${li}`) : [createElement("br", { key: `p${pi}b${li}` }), ...parseInline(line, `p${pi}l${li}`)]
      )
    )
  );
}

/*
 * parseInline(line, keyPrefix): BOLD AND ITALIC INSIDE ONE LINE
 * ------------------------------------------------------------
 * Walks one line of text and splits it into styled pieces. The
 * pattern looks for **bold** first, then *italic*: each match becomes
 * a <strong> or <em> element, and the plain text between matches stays
 * plain. A star with no partner (for example, "2d4 * 2", or a lone
 * "*" at the end of a line) matches nothing, so it is shown exactly
 * as typed instead of breaking the line. The keys keep React happy
 * when a line has several pieces.
 */
export function parseInline(line, keyPrefix = "") {
  const pieces = [];
  // **bold** needs at least one character that is not a star inside,
  // and so does *italic*: that is what stops "****" or a lone "*"
  // from matching. Bold is tried first, so "**words**" never gets
  // read as two italic marks.
  const pattern = /\*\*([^*]+)\*\*|\*([^*]+)\*/g;
  let last = 0;
  let n = 0;
  let m;
  while ((m = pattern.exec(line)) !== null) {
    if (m.index > last) pieces.push(line.slice(last, m.index));
    if (m[1] !== undefined) {
      pieces.push(createElement("strong", { key: `${keyPrefix}s${n++}` }, m[1]));
    } else {
      pieces.push(createElement("em", { key: `${keyPrefix}s${n++}` }, m[2]));
    }
    last = m.index + m[0].length;
  }
  if (last < line.length) pieces.push(line.slice(last));
  return pieces;
}
