package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.Rarity;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This file lists the shapes of the JSON bodies the frontend sends to
 * the backend. Each shape is a "record": a short, fixed list of fields
 * with names and types, and nothing else. A record is immutable, which
 * just means its fields cannot be changed after it is built, and it
 * comes with no extra boilerplate code to write.
 * Controllers take these records instead of raw maps, so the shape of
 * every request is written down in one place, the fields are typed
 * (a number is a number, not a string that might be a number), and
 * the validation rules written on each field (like @Min(1), which
 * means "this number must be at least 1") are checked automatically
 * before the controller method even runs. If a request breaks a rule,
 * Spring answers 400 (Bad Request) instead of running the method.
 * The private constructor at the bottom stops anyone from creating a
 * Requests object itself: this class is only a container for the
 * record shapes, never something you build.
 */
public final class Requests {

    private Requests() {
    }

    /*
     * DamageRequest: the body for "take damage".
     * -----------------------------------------
     * One field: amount, the HP to lose. @Min(1) means it must be at
     * least 1. You cannot take 0 or negative damage: a negative amount
     * would secretly heal you, which is why the rule exists.
     * Example body: {"amount": 8}
     */
    public record DamageRequest(@Min(1) int amount) {
    }

    /*
     * HealRequest: the body for "heal".
     * --------------------------------
     * One field: amount, the HP to gain. Same @Min(1) rule as damage,
     * for the same reason: healing by 0 or a negative number makes no
     * sense. Example body: {"amount": 5}
     */
    public record HealRequest(@Min(1) int amount) {
    }

    /*
     * CreateResourceRequest: the body for "add a tracked resource".
     * ------------------------------------------------------------
     * Two fields: name (for example "Spell Slots") and max (how many
     * uses it has when full). @NotBlank means the name cannot be empty
     * or just spaces. @Min(1) means max must be at least 1: a resource
     * with 0 uses is useless. The new resource starts full.
     * Example body: {"name": "Wild Shape", "max": 2}
     */
    public record CreateResourceRequest(@NotBlank String name, @Min(1) int max) {
    }

    /*
     * CreateItemRequest: the body for "add an inventory item".
     * -------------------------------------------------------
     * Thirteen fields, in order: name, quantity, notes, category,
     * subcategory, weight, rarity, description, effectText, price,
     * maxCharges, currentCharges, tags.
     * - name must not be blank (@NotBlank), and quantity must be at
     * least 1 (@Min(1)): you cannot add zero of an item.
     * - notes is free text and may be left out (null means "no notes").
     * - category, subcategory, weight, and rarity are optional.
     * Omitted means MISC / NONE / 0 lb / COMMON: the service fills
     * those defaults in, except a WEAPON with no subcategory becomes
     * MAIN_HAND. Weight must not be negative when it is supplied
     * (@DecimalMin("0.0")).
     * - category + subcategory is the pair that decides which
     * paper-doll slot the item can go into later. A helmet is sent
     * as category GEAR with subcategory HEAD.
     * - description is the flavor text, shown when you tap the item.
     * It may be left out (null means "no description yet").
     * - effectText is the in-game effects, shown under their own
     * "Effects" heading on the detail sheet. It may be left out
     * (null means "no effects written yet").
     * - price is the cost in gold pieces, with two decimal places.
     * It may be left out (null means "price unknown"), and must not
     * be negative when it is supplied (@DecimalMin("0.0")).
     * - maxCharges is how many charges the item holds when full. It
     * may be left out (null means "this item has no charges"), and
     * must not be negative when it is supplied (@Min(0)).
     * - currentCharges is how many are left right now. It may be left
     * out (null means "start full"), and must not be negative when
     * it is supplied (@Min(0)). Above the max, the service pulls it
     * back down to the max.
     * - tags is a list of short labels, for example ["healing",
     * "magical"]. It may be left out (null means "no tags"). The
     * service lowercases them and reuses tag rows that already exist.
     * Example body:
     * {"name": "Wand of Fireballs", "quantity": 1, "category": "TREASURE",
     * "weight": 1, "rarity": "RARE",
     * "description": "A charred oak wand, warm to the touch.",
     * "effectText": "7 charges. Cast fireball, spending 1 charge.",
     * "price": 500, "maxCharges": 7, "tags": ["wand", "fire"]}
     */
    public record CreateItemRequest(@NotBlank String name, @Min(1) int quantity, String notes,
            ItemCategory category, ItemSubcategory subcategory,
            @DecimalMin(value = "0.0", message = "weight must not be negative") Double weight,
            Rarity rarity,
            String description,
            String effectText,
            @DecimalMin(value = "0.0", message = "price must not be negative") BigDecimal price,
            @Min(0) Integer maxCharges,
            @Min(0) Integer currentCharges,
            List<String> tags) {
    }

    /*
     * AddFromCatalogRequest: the body for "add a catalog item".
     * --------------------------------------------------------
     * Two fields: which catalog entry (its id), and how many of it.
     * The quantity must be at least 1 (@Min(1)): you cannot add zero
     * of an item. The entry's name, category, description, effect
     * text, price, and tags are copied from the catalog by the service,
     * so the frontend never sends them: that is what keeps the catalog
     * the single source of truth for what a longsword costs.
     * Example body: {"catalogItemId": 4, "quantity": 2}
     */
    public record AddFromCatalogRequest(@NotNull Long catalogItemId, @Min(1) int quantity) {
    }

    /*
     * EquipItemRequest: the body for "equip this item".
     * ------------------------------------------------
     * One field: slot, the paper-doll slot to put the item into (for
     * example "MAIN_HAND"). @NotNull means the slot must be supplied:
     * an equip request with no slot has nowhere to put the item.
     * The service then checks the item's (category, subcategory) pair
     * against that slot's accepted pairs, and rejects the equip if
     * the pair does not fit. Example body: {"slot": "HEAD"}
     */
    public record EquipItemRequest(@NotNull EquipmentSlot slot) {
    }

    /*
     * SwitchWeaponSetRequest: the body for "switch weapon set".
     * --------------------------------------------------------
     * One field: weaponSet, the set to switch to, 1 or 2. @Min(1) and
     * 
     * @Max(2) mean anything else is rejected with a 400 (Bad Request)
     * before the controller method even runs: there are exactly two
     * sets, so a third set does not exist to switch to.
     * Example body: {"weaponSet": 2}
     */
    public record SwitchWeaponSetRequest(@Min(1) @Max(2) int weaponSet) {
    }

    /*
     * SetQuantityRequest: the body for "set this stack's quantity".
     * -----------------------------------------------------------
     * One field: quantity, the new count for the stack (for example
     * 3, for rations x3). @Min(0) means a negative count is rejected
     * with a 400 (Bad Request) before the controller method even
     * runs. Zero is allowed: it means "remove the stack entirely",
     * the same as using the last potion.
     * Example body: {"quantity": 3}
     */
    public record SetQuantityRequest(@Min(0) int quantity) {
    }

    /*
     * CraftRecipeRequest: the body for "craft this recipe".
     * ---------------------------------------------------
     * One field: quantity, how many times to run the recipe (for
     * example 3, to brew 3 potions at once). @Min(1) means a craft
     * of 0 or fewer is rejected with a 400 (Bad Request) before the
     * controller method even runs. The service checks the
     * ingredients and gold for the whole batch before it takes
     * anything, so a failed craft leaves the inventory untouched.
     * Example body: {"quantity": 3}
     */
    public record CraftRecipeRequest(@Min(1) int quantity) {
    }

    /*
     * SetGoldRequest: the body for "set this character's gold".
     * -------------------------------------------------------
     * One field: gold, the new gold-piece count (for example 120,
     * after the party splits loot). @Min(0) means a negative count
     * is rejected with a 400 (Bad Request) before the controller
     * method even runs: a character cannot carry less than zero gold.
     * Example body: {"gold": 120}
     */
    public record SetGoldRequest(@Min(0) int gold) {
    }

    /*
     * CreateRecipeRequest: the body for "add a recipe to the book".
     * -----------------------------------------------------------
     * DM only. Six fields, in order: name, toolName,
     * outputCatalogItemId, outputQuantity, goldCost, ingredients.
     * - name is what the recipe is called, for example "Brew Healing
     * Potion". @NotBlank means it cannot be empty or just spaces,
     * and the service rejects a name the book already has.
     * - toolName is the artisan tool the crafter must own, by exact
     * item name, for example "Herbalism Kit". Owning it is what
     * makes the recipe visible; the tool itself is never consumed.
     * - outputCatalogItemId is the catalog item one craft yields, for
     * example the Potion of Healing entry. The output must already
     * exist in the catalog, so a crafted item arrives with its
     * category, tags, price, and everything else already attached.
     * - outputQuantity is how many of that item one craft makes,
     * usually 1. @Min(1) means it must be at least 1.
     * - goldCost is the gold pieces one craft costs, or null for
     * "free". Some recipes are free to make; the rest charge per
     * craft. @Min(0) means a negative cost is rejected.
     * - ingredients is the list of what one craft consumes, each an
     * item name plus a count, for example [{"name": "Mandrake Root",
     * "quantity": 2}]. @NotNull means the list must be supplied, and
     * the service rejects an empty list and any count below 1.
     * Example body:
     * {"name": "Brew Potion of Healing", "toolName": "Herbalism Kit",
     * "outputCatalogItemId": 38, "outputQuantity": 1, "goldCost": null,
     * "ingredients": [{"name": "Mandrake Root", "quantity": 2}]}
     */
    public record CreateRecipeRequest(@NotBlank String name, @NotBlank String toolName,
            @NotNull Long outputCatalogItemId,
            @Min(1) int outputQuantity,
            @Min(0) Integer goldCost,
            @NotNull List<RecipeIngredientRequest> ingredients) {
    }

    /*
     * RecipeIngredientRequest: one ingredient inside a create-recipe
     * body. Two fields: name, the ingredient by exact item name (for
     * example "Mandrake Root"), and quantity, how many of it ONE
     * craft consumes. @Min(1) means a count below 1 is rejected.
     */
    public record RecipeIngredientRequest(@NotBlank String name, @Min(1) int quantity) {
    }
}
