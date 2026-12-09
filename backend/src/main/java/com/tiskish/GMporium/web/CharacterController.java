package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.TrackedResource;
import com.tiskish.GMporium.service.CharacterService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is a "controller". Think of it as the front desk of the backend:
 * it receives a web request (for example, "show me all characters" or
 * "Uri takes 8 damage"), passes it to CharacterService (the brains, in
 * service/CharacterService.java), and sends the answer back.
 *
 * This file is THIN on purpose: it contains no game rules and no
 * database code. All of that lives in the service. That split is what
 * makes the service easy to test without starting a web server.
 *
 * WHERE THE PER-PLAYER RULES LIVE
 * -------------------------------
 * The rule "a player only sees their own character" is enforced in
 * CharacterService, not here. That matters, because the service is the
 * one place every request passes through, so the check cannot be
 * skipped by calling a different web address. The one thing this file
 * does for that rule is in list() below: it asks the service for the
 * characters the CURRENT user may see, instead of asking for everyone.
 * Every other method here gets its check for free, because the service
 * methods they call (findById, applyDamage, and so on) check ownership
 * before they do anything.
 */

@RestController
@RequestMapping("/api/characters")
public class CharacterController {

    /*
     * THE SERVICE WE DELEGATE TO
     * ---------------------------
     * Spring hands us one CharacterService when this controller is
     * created (constructor injection). Every method below calls it.
     * We never talk to the database directly from this file.
     */
    private final CharacterService service;

    /*
     * THE CONSTRUCTOR
     * ---------------
     * Spring calls this once at startup and passes in the service.
     * We store it in the field above so the methods below can use it.
     */
    public CharacterController(CharacterService service) {
        this.service = service;
    }

    /*
     * list() — GET /api/characters
     * ----------------------------
     * Show the list of characters on the login screen.
     * This is the ONLY list method, and it is filtered by who is asking:
     * - The DM (login "dm") gets the whole party, all four characters.
     * - A player (login "jelly", for example) gets only the characters
     * they own. For Jelly that is just Jelly's sheet.
     * How? We call service.findVisibleToCurrentUser(). That method looks
     * at who is logged in (Spring Security already knows), and returns
     * either everyone (DM) or only the caller's own characters (player).
     * The old code called service.findAll() here, which returned every
     * character to every player. That one line was the whole leak.
     * The frontend needs no change for this to work: App.jsx simply
     * shows whatever list this endpoint returns.
     */
    @GetMapping
    public List<PlayerCharacter> list() {
        return service.findVisibleToCurrentUser();
    }

    /*
     * get() — GET /api/characters/{id}
     * --------------------------------
     * Show ONE character by its id number (for example, /api/characters/2).
     * The service's findById() loads the character AND checks ownership:
     * a player asking for someone else's id gets a 403 (Forbidden)
     * instead of that character. The DM gets any character.
     */
    @GetMapping("/{id}")
    public PlayerCharacter get(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    /*
     * create() — POST /api/characters
     * -------------------------------
     * Create a brand-new character. Only the DM may do this, which is
     * what @PreAuthorize("hasRole('DM')") means: Spring checks the
     * caller's role before this method even runs, and a player gets a
     * 403. Players get their character from the DM, they do not create
     * their own.
     * 
     * @Valid means "check the request body against the validation rules
     * on PlayerCharacter first" (for example, the name must not be blank).
     * 
     * @ResponseStatus(CREATED) means a successful create answers with
     * HTTP 201 instead of the usual 200.
     * IMPORTANT FOR THE DM: set ownerUsername on the new character to
     * the player's login name (for example "jelly"). If you leave it
     * blank, no player will ever see that character.
     */
    @PreAuthorize("hasRole('DM')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerCharacter create(@Valid @RequestBody PlayerCharacter character) {
        return service.create(character);
    }

    /*
     * delete() — DELETE /api/characters/{id}
     * --------------------------------------
     * Delete a character. DM only, same @PreAuthorize rule as create().
     * The service also checks ownership when it loads the character, so
     * this is protected twice. @ResponseStatus(NO_CONTENT) means a
     * successful delete answers with HTTP 204 and no body at all.
     */
    @PreAuthorize("hasRole('DM')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }

    /*
     * damage() — POST /api/characters/{id}/damage
     * -------------------------------------------
     * Take damage: send {"amount": 8} in the request body and the
     * character loses 8 HP (never below 0). The service checks ownership
     * first, so a player cannot damage someone else's character.
     * Returns the updated character, so the frontend can swap it straight
     * into the screen without asking for the list again.
     */
    @PostMapping("/{id}/damage")
    public PlayerCharacter damage(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.DamageRequest body) {
        return service.applyDamage(id, body.amount());
    }

    /*
     * heal() — POST /api/characters/{id}/heal
     * ---------------------------------------
     * Heal: send {"amount": 5} and the character gains 5 HP (never above
     * their maximum). Same ownership check as damage(), inside the service.
     * Returns the updated character.
     */
    @PostMapping("/{id}/heal")
    public PlayerCharacter heal(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.HealRequest body) {
        return service.applyHeal(id, body.amount());
    }

    /*
     * longRest() — POST /api/characters/{id}/long-rest
     * ------------------------------------------------
     * A long rest: full HP, every tracked resource refills to its
     * maximum, and every charged item refills to full too. Same
     * ownership check as damage(), inside the service. Returns the
     * updated character.
     */
    @PostMapping("/{id}/long-rest")
    public PlayerCharacter longRest(@PathVariable("id") Long id) {
        return service.longRest(id);
    }

    /*
     * refillAllCharges() — POST /api/characters/{id}/refill-charges
     * -------------------------------------------------------------
     * Refill every charged item the character owns back to full, in
     * one go, without a long rest. This is the "Refill all" button on
     * the inventory screen's Charges card. Same ownership check as
     * longRest(), inside the service. Returns the updated character.
     */
    @PostMapping("/{id}/refill-charges")
    public PlayerCharacter refillAllCharges(@PathVariable("id") Long id) {
        return service.refillAllCharges(id);
    }

    /*
     * setGold() — POST /api/characters/{id}/gold
     * ------------------------------------------
     * Set how much gold a character carries, for example after the
     * party splits loot. The body holds the new count, for example
     * {"gold": 120}. The service rejects a negative count. Same
     * ownership check as every other character change, inside the
     * service. Returns the updated character.
     */
    @PostMapping("/{id}/gold")
    public PlayerCharacter setGold(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.SetGoldRequest body) {
        return service.setGold(id, body.gold());
    }

    /*
     * addResource() — POST /api/characters/{id}/resources
     * ---------------------------------------------------
     * Add a new tracked resource to a character, for example "Spell
     * Slots" with a maximum of 2. The new resource starts full.
     * Same ownership check as damage(), inside the service.
     * Returns just the new resource (not the whole character).
     */
    @PostMapping("/{id}/resources")
    @ResponseStatus(HttpStatus.CREATED)
    public TrackedResource addResource(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.CreateResourceRequest body) {
        return service.addResource(id, body.name(), body.max());
    }

    /*
     * addItem() — POST /api/characters/{id}/items
     * -------------------------------------------
     * Add a new inventory item to a character's backpack. The request
     * body carries the item's category AND subcategory: for example, a
     * helmet is category GEAR with subcategory HEAD, and that pair is
     * what later decides whether it can go in the head slot. If the
     * subcategory is left out, the service fills in NONE (or MAIN_HAND
     * for a weapon). It also carries the detail-sheet fields: a
     * description (the flavor text), the in-game effects, a price in
     * gold, and the tag names (the service cleans the tags up and
     * reuses tag rows that already exist).
     * Like every other mutation in this app, it returns the updated
     * character (not just the new item) so the UI can swap it straight
     * in. Same ownership check as damage(), inside the service.
     */
    @PostMapping("/{id}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerCharacter addItem(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.CreateItemRequest body) {
        return service.addItem(id, body.name(), body.quantity(), body.notes(),
                body.category(), body.subcategory(),
                body.weight() == null ? 0 : body.weight(), body.rarity(),
                body.description(), body.effectText(), body.price(),
                body.maxCharges(), body.currentCharges(), body.tags())
                .getCharacter();
    }

    /*
     * addFromCatalog() — POST /api/characters/{id}/items/from-catalog
     * --------------------------------------------------------------
     * Add a catalog item to a character's backpack. The request body
     * carries only the catalog entry's id and how many of it: the
     * service copies the name, price, description, effect text, and
     * tags from the catalog itself. Like addItem() above, it returns the updated
     * character (not just the new item) so the UI can swap it straight
     * in. Same ownership check as addItem(), inside the service.
     */
    @PostMapping("/{id}/items/from-catalog")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerCharacter addFromCatalog(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.AddFromCatalogRequest body) {
        return service.addFromCatalog(id, body.catalogItemId(), body.quantity())
                .getCharacter();
    }

    /*
     * switchWeaponSet() — POST /api/characters/{id}/weapon-set
     * --------------------------------------------------------
     * Flip the character's active weapon set between 1 and 2, Diablo
     * style. Send {"weaponSet": 2} in the request body. The service
     * checks ownership first, so a player cannot flip someone else's
     * set, and rejects any number that is not 1 or 2.
     * Nothing is equipped or unequipped by this call: it only changes
     * which set the paper doll shows. Returns the updated character,
     * so the frontend can swap it straight in.
     */
    @PostMapping("/{id}/weapon-set")
    public PlayerCharacter switchWeaponSet(@PathVariable("id") Long id,
            @Valid @RequestBody Requests.SwitchWeaponSetRequest body) {
        return service.switchWeaponSet(id, body.weaponSet());
    }
}
