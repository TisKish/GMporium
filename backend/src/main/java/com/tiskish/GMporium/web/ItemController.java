package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.service.CharacterService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is a "controller" for inventory actions: equip an item, unequip
 * it, use a potion, spend one of an item's charges, refill those
 * charges, or drop an item. Like CharacterController, it is
 * THIN on purpose: it only takes the web request and hands it to
 * CharacterService (the brains), then sends the answer back. It holds
 * no game rules and no ownership rules of its own.
 *
 * WHERE THE PER-PLAYER RULES LIVE
 * -------------------------------
 * The rule "a player may only touch their OWN items" is enforced in
 * CharacterService, not here. Each service method in this file's path
 * (equipItem, unequipItem, useItem, useCharge, refillCharges,
 * setQuantity, removeItem, attuneItem, unattuneItem) loads the item, finds the character that
 * item belongs to, and calls requireAccess() on that character
 * BEFORE doing anything. So a player who guesses another player's
 * item id number still gets a 403 (Forbidden) instead of equipping,
 * using, or dropping that item. The DM may touch any item.
 * That is why you will not see any ownership code in this file: it is
 * already handled one layer down, in exactly one place, so it cannot
 * be forgotten on one endpoint and remembered on another.
 *
 * EVERY METHOD BELOW RETURNS THE UPDATED CHARACTER
 * ------------------------------------------------
 * That is the app's UI convention: the frontend takes the returned
 * character and swaps it straight into the screen, with no extra
 * request needed. (The one exception is the naming: "drop" here is the
 * DELETE endpoint, which also returns the updated character.)
 */
@RestController
public class ItemController {

    /*
     * THE SERVICE WE DELEGATE TO
     * ---------------------------
     * Spring hands us one CharacterService when this controller is
     * created. Every method below calls it, and the service is where
     * the ownership check happens. We never talk to the database here.
     */
    private final CharacterService service;

    /*
     * THE CONSTRUCTOR
     * ---------------
     * Spring calls this once at startup and passes in the service.
     * We store it in the field above so the methods below can use it.
     */
    public ItemController(CharacterService service) {
        this.service = service;
    }

    /*
     * equip() — POST /api/items/{id}/equip
     * ------------------------------------
     * Put an item into a paper-doll slot. Send {"slot": "MAIN_HAND"} in
     * the request body. If the slot already holds something, that old
     * item is swapped back to the backpack.
     * Ownership: the service checks that the item belongs to the caller
     * (or the caller is the DM) before it checks whether the slot fits
     * the item. A player equipping someone else's sword gets a 403.
     * Returns the updated character.
     */
    @PostMapping("/api/items/{id}/equip")
    public PlayerCharacter equip(@PathVariable("id") Long id,
                                 @Valid @RequestBody Requests.EquipItemRequest body) {
        return service.equipItem(id, body.slot());
    }

    /*
     * unequip() — POST /api/items/{id}/unequip
     * ----------------------------------------
     * Take an item out of its paper-doll slot and put it back in the
     * backpack. In this app that just means clearing the item's slot.
     * Ownership: the service checks that the item belongs to the caller
     * (or the caller is the DM) before clearing anything. Returns the
     * updated character.
     */
    @PostMapping("/api/items/{id}/unequip")
    public PlayerCharacter unequip(@PathVariable("id") Long id) {
        return service.unequipItem(id);
    }

    /*
     * use() — POST /api/items/{id}/use
     * --------------------------------
     * Use one charge of a consumable (a potion, a ration, and so on).
     * The quantity drops by 1, and the stack disappears at zero.
     * Ownership: the service checks that the item belongs to the caller
     * (or the caller is the DM) before using it. A player cannot drink
     * someone else's potion. Returns the updated character.
     */
    @PostMapping("/api/items/{id}/use")
    public PlayerCharacter use(@PathVariable("id") Long id) {
        return service.useItem(id);
    }

    /*
     * useCharge() — POST /api/items/{id}/use-charge
     * ---------------------------------------------
     * Spend one charge of an item (a wand, a staff, and so on). The
     * charge count drops by 1; the quantity never changes, and the
     * item stays in the backpack at zero until it is refilled.
     * Ownership: the service checks that the item belongs to the caller
     * (or the caller is the DM) before spending it. Returns the
     * updated character.
     */
    @PostMapping("/api/items/{id}/use-charge")
    public PlayerCharacter useCharge(@PathVariable("id") Long id) {
        return service.useCharge(id);
    }

    /*
     * attune() — POST /api/items/{id}/attune
     * --------------------------------------
     * Attune to an item, taking one of the character's three
     * attunement slots. Only an item carrying the "attunement" tag
     * may be attuned, and a fourth attunement is refused with a
     * message telling the player to unattune from one first.
     * Ownership: the service checks that the item belongs to the
     * caller (or the caller is the DM) before attuning. Returns the
     * updated character.
     */
    @PostMapping("/api/items/{id}/attune")
    public PlayerCharacter attune(@PathVariable("id") Long id) {
        return service.attuneItem(id);
    }

    /*
     * unattune() — POST /api/items/{id}/unattune
     * ------------------------------------------
     * Break the attunement to an item, freeing its slot for another
     * item. Ownership: the service checks that the item belongs to
     * the caller (or the caller is the DM) before unattuning.
     * Returns the updated character.
     */
    @PostMapping("/api/items/{id}/unattune")
    public PlayerCharacter unattune(@PathVariable("id") Long id) {
        return service.unattuneItem(id);
    }

    /*
     * refillCharges() — POST /api/items/{id}/refill-charges
     * -----------------------------------------------------
     * Refill an item's charges back to full (its max). Ownership: the
     * service checks that the item belongs to the caller (or the
     * caller is the DM) before refilling it. Returns the updated
     * character.
     */
    @PostMapping("/api/items/{id}/refill-charges")
    public PlayerCharacter refillCharges(@PathVariable("id") Long id) {
        return service.refillCharges(id);
    }

    /*
     * setQuantity() — POST /api/items/{id}/quantity
     * ---------------------------------------------
     * Set how many of an item a stack holds. Send {"quantity": 3} in
     * the request body. At zero the stack is removed entirely, the
     * same as using the last potion. Ownership: the service checks
     * that the item belongs to the caller (or the caller is the DM)
     * before changing it. Returns the updated character.
     */
    @PostMapping("/api/items/{id}/quantity")
    public PlayerCharacter setQuantity(@PathVariable("id") Long id,
                                       @Valid @RequestBody Requests.SetQuantityRequest body) {
        return service.setQuantity(id, body.quantity());
    }

    /*
     * drop() — DELETE /api/items/{id}
     * -------------------------------
     * Drop (delete) an item from the inventory entirely.
     * Ownership: the service checks that the item belongs to the caller
     * (or the caller is the DM) before deleting it. A player cannot
     * throw away someone else's gear. Returns the updated character.
     */
    @DeleteMapping("/api/items/{id}")
    public PlayerCharacter drop(@PathVariable("id") Long id) {
        return service.removeItem(id);
    }
}
