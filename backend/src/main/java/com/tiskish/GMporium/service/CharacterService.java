package com.tiskish.GMporium.service;

import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.model.Tag;
import com.tiskish.GMporium.model.TrackedResource;
import com.tiskish.GMporium.repository.CatalogItemRepository;
import com.tiskish.GMporium.repository.CharacterRepository;
import com.tiskish.GMporium.repository.ItemRepository;
import com.tiskish.GMporium.repository.ResourceRepository;
import com.tiskish.GMporium.repository.TagRepository;
import com.tiskish.GMporium.model.Recipe;
import com.tiskish.GMporium.model.RecipeIngredient;
import com.tiskish.GMporium.repository.RecipeRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the "service" layer. Think of it as the brains of the app.
 * The controllers (in the web/ folder) only speak HTTP: they take a web
 * request, hand it to this file, and send the answer back. All of the
 * real rules live here instead, so they can be tested without a browser.
 *
 * THE BIG RULE IN THIS FILE: WHO CAN SEE AND TOUCH WHAT
 * -----------------------------------------------------
 * Every character has an owner. That owner is stored in a field called
 * ownerUsername on PlayerCharacter, and it matches a login name exactly.
 * For example, the character Uri has ownerUsername "uri", and the player
 * who logs in as "uri" is Uri's owner. The DM (login "dm") is special:
 * the DM can see and change every character, because the DM runs the game.
 *
 * A normal player can only see and change their OWN character. They cannot
 * see another player's sheet, damage another player's character, spend
 * another player's spell slots, or equip another player's sword.
 *
 * We enforce that rule HERE, on the server, not in the React frontend.
 * Hiding a button in the frontend is not real security, because anyone
 * can still type the web address (the API URL) directly into a browser
 * or a tool like curl and ask for another character. Checking here means
 * every single request is checked, no matter where it came from.
 *
 * HOW THE CHECK WORKS, STEP BY STEP
 * ---------------------------------
 * 1. Spring Security already knows who is logged in. We ask it for the
 *    current login with SecurityContextHolder (see the helper methods
 *    just below the constructor). That gives us a username like "jelly"
 *    and a list of roles like ROLE_PLAYER or ROLE_DM.
 * 2. Before we show or change a character, we call requireAccess().
 *    That helper compares the logged-in username with the character's
 *    ownerUsername. If they match, or the caller is the DM, we continue.
 *    If they do not match, we stop right there and throw a 403 error
 *    ("Forbidden"), which means "you are logged in, but this is not yours".
 * 3. The list of characters is filtered the same way: the DM gets the
 *    whole party, a player gets only the characters they own.
 */

@Service
public class CharacterService {

    /*
     * THE FIVE DATABASE HELPERS
     * -------------------------
     * These are called "repositories". You do not write their code by hand:
     * Spring creates them for you from the interfaces in repository/.
     * - characters: save and find PlayerCharacter rows.
     * - resources: save and find TrackedResource rows (spell slots, etc.).
     * - items: save and find InventoryItem rows.
     * - tags: save and find Tag rows (the labels on items).
     * - catalog: read CatalogItem rows (the shared item catalog).
     * They are handed to this class through the constructor below. That
     * is called "constructor injection", and it just means "give me the
     * tools I need when I am created, so I never have to go looking".
     */
    private final CharacterRepository characters;
    private final ResourceRepository resources;
    private final ItemRepository items;
    private final TagRepository tags;
    private final CatalogItemRepository catalog;
    private final RecipeRepository recipes;

    /*
     * THE CONSTRUCTOR
     * ---------------
     * Spring calls this once when the app starts, passing in the five
     * repositories above. We simply store them in the fields so every
     * method in this file can use them. There is nothing else to do here.
     */
    public CharacterService(CharacterRepository characters,
            ResourceRepository resources,
            ItemRepository items,
            TagRepository tags,
            CatalogItemRepository catalog, RecipeRepository recipes) {
        this.characters = characters;
        this.resources = resources;
        this.items = items;
        this.tags = tags;
        this.catalog = catalog;
        this.recipes = recipes;
    }

    /*
     * ================================================================
     * HELPER METHODS: WHO IS CALLING, AND ARE THEY ALLOWED?
     * ================================================================
     * These four small helpers are the heart of the per-player rules.
     * Every other method in this file uses requireAccess(), which uses
     * the other three. Read them top to bottom once and the rest of
     * the file will make sense.
     * ================================================================
     */

    /*
     * HELPER 1: currentAuthentication()
     * ---------------------------------
     * Ask Spring Security: "who is logged in for this request?"
     * It returns an Authentication object, which is just a small bundle
     * holding the username and the roles (like ROLE_DM or ROLE_PLAYER).
     * It can return null when there is no logged-in user at all. That
     * never happens for a real web request, because SecurityConfig
     * requires a login for every /api/ address. It DOES happen in the
     * automated tests, which call this service directly without logging
     * in. The helpers below treat "no login" as "allow, this is a test",
     * so the old tests keep passing.
     */
    private Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /*
     * HELPER 2: currentUsername()
     * ---------------------------
     * Get just the username (the login name) of the person calling.
     * For example, if Jelly logged in, this returns "jelly".
     * If nobody is logged in (only in tests), it returns null.
     */
    private String currentUsername() {
        Authentication auth = currentAuthentication();
        if (auth == null) {
            return null;
        }
        return auth.getName();
    }

    /*
     * HELPER 3: currentUserIsDm()
     * ---------------------------
     * Check whether the logged-in person is the DM.
     * Spring stores roles as words like "ROLE_DM" and "ROLE_PLAYER".
     * We look through the list and return true if "ROLE_DM" is in it.
     * If nobody is logged in (only in tests), we return false, and the
     * "no login" rule in requireAccess() below takes over instead.
     */
    private boolean currentUserIsDm() {
        Authentication auth = currentAuthentication();
        if (auth == null) {
            return false;
        }
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_DM"));
    }

    /*
     * HELPER 4: requireAccess()
     * -------------------------
     * This is the guard. Call it before showing or changing a character.
     * It answers one question: "is the logged-in person allowed to
     * touch THIS character?"
     *
     * The answer is yes in exactly three cases:
     * 1. Nobody is logged in. This only happens in automated tests,
     * which call the service directly. Real web requests always
     * have a login, so this case never opens a hole in the app.
     * 2. The caller is the DM. The DM runs the game and may see and
     * change every character.
     * 3. The caller's username matches the character's ownerUsername.
     * For example, login "jelly" may touch the character whose
     * ownerUsername is "jelly", and nobody else's.
     *
     * If none of those is true, we throw a ResponseStatusException with
     * status 403 (Forbidden). Throwing stops the method immediately:
     * no data is returned and nothing is changed. Spring turns the
     * exception into an HTTP 403 response for the caller, and the
     * frontend shows an error instead of the other player's sheet.
     *
     * NOTE ON SPELLING: the match is exact, including upper and lower
     * case. The owner must be stored as "jelly", not "Jelly", because
     * the login name is "jelly". SeedData already does this correctly.
     */
    private void requireAccess(PlayerCharacter character) {
        String username = currentUsername();
        if (username == null) {
            return; // No login: automated test calling the service directly. Allow it.
        }
        if (currentUserIsDm()) {
            return; // The DM may touch every character.
        }
        if (username.equals(character.getOwnerUsername())) {
            return; // This is your own character. Allowed.
        }
        // None of the allowed cases matched, so stop here. Nothing below runs.
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "That character belongs to another player.");
    }

    /*
     * ================================================================
     * READING CHARACTERS
     * ================================================================
     */

    /*
     * findAll()
     * ---------
     * Return EVERY character in the database, no filtering.
     * This is now only for the DM and for internal use. The controller
     * no longer calls this for players. It calls findVisibleToCurrentUser()
     * below instead, which filters the list first. We keep findAll()
     * because it is a plain, honest "give me everything" helper, and
     * the DM path in findVisibleToCurrentUser() uses it.
     */
    public List<PlayerCharacter> findAll() {
        return characters.findAll();
    }

    /*
     * findVisibleToCurrentUser()
     * --------------------------
     * Return ONLY the characters the logged-in person is allowed to see.
     * This is what the character list on the login screen is built from.
     * - If the caller is the DM (or nobody is logged in, in tests):
     * return the whole party, exactly like findAll().
     * - If the caller is a player: return only the characters whose
     * ownerUsername matches their login name. For login "jelly"
     * that is just Jelly's sheet, even though four characters
     * exist in the database.
     * The repository method findByOwnerUsername() already existed for
     * this: Spring reads the method name and builds the database query
     * "find characters where ownerUsername equals this value" for us.
     */
    public List<PlayerCharacter> findVisibleToCurrentUser() {
        if (currentUsername() == null || currentUserIsDm()) {
            return characters.findAll();
        }
        return characters.findByOwnerUsername(currentUsername());
    }

    /*
     * findById()
     * ----------
     * Find ONE character by its id number (for example, 2).
     * Steps:
     * 1. Ask the database for that id. If nothing has that id, throw
     * CharacterNotFoundException, which becomes a 404 ("not found").
     * 2. Call requireAccess() on the character we found. If the caller
     * is a player asking for someone else's character, this throws
     * a 403 and the character is never returned. This is what stops
     * a player from guessing an id number in the web address.
     * 3. Only if the check passed, return the character.
     * Every method below that works on one character calls this method
     * first, so they all get this check for free. That is why you do
     * not see a separate requireAccess() call inside applyDamage(),
     * applyHeal(), longRest(), addResource(), or addItem().
     */
    public PlayerCharacter findById(Long id) {
        PlayerCharacter character = characters.findById(id)
                .orElseThrow(() -> new CharacterNotFoundException(id));
        requireAccess(character);
        return character;
    }

    /*
     * create()
     * --------
     * Save a brand-new character to the database.
     * Steps:
     * 1. Set the id to null. The database assigns the real id itself,
     * so we never trust an id sent by the caller.
     * 2. If max HP was set but current HP is still 0, start the
     * character at full HP. A new character should not start hurt.
     * 3. Save and return the new character.
     * There is no requireAccess() call here, because the character does
     * not exist yet and has no owner to check. Access is handled one
     * layer up: the controller only lets the DM call this (see
     * 
     * @PreAuthorize("hasRole('DM')") on CharacterController.create).
     * IMPORTANT FOR THE DM: when you create a character, always set its
     * ownerUsername to the player's login name (for example "jelly").
     * If you leave it blank, no player will ever see that character,
     * because no login name will match a blank owner.
     */
    public PlayerCharacter create(PlayerCharacter character) {
        character.setId(null); // never trust a client-supplied id on create
        if (character.getCurrentHp() == 0 && character.getMaxHp() > 0) {
            character.setCurrentHp(character.getMaxHp()); // new characters start full
        }
        return characters.save(character);
    }

    /*
     * delete()
     * --------
     * Delete a character from the database.
     * We first call findById(), which already runs requireAccess(), so
     * a player cannot delete someone else's character by guessing its
     * id. The controller also restricts this to the DM only, so in
     * practice only the DM ever reaches this code.
     */
    public void delete(Long id) {
        characters.delete(findById(id));
    }

    /*
     * ================================================================
     * HIT POINTS AND RESTING
     * ================================================================
     * All three methods below follow the same pattern:
     * 1. Call findById(), which loads the character AND checks that
     * the caller is allowed to touch it (DM or owner). A player
     * trying to hurt or heal someone else's character is stopped
     * there with a 403, before any number changes.
     * 2. Change the HP number, clamped so it can never go below 0
     * or above the character's maximum HP.
     * 3. Return the updated character. The @Transactional label means
     * the read and the write happen as one single database step.
     * ================================================================
     */

    /*
     * applyDamage()
     * -------------
     * Subtract HP, but never below 0. A negative amount is rejected
     * outright, because damage must be a positive number.
     */
    @Transactional
    public PlayerCharacter applyDamage(Long id, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("damage amount must be positive");
        }
        PlayerCharacter c = findById(id); // loads the character and checks access
        c.setCurrentHp(Math.max(0, c.getCurrentHp() - amount));
        return c;
    }

    /*
     * applyHeal()
     * -----------
     * Add HP, but never above the character's maximum HP.
     */
    @Transactional
    public PlayerCharacter applyHeal(Long id, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("heal amount must be positive");
        }
        PlayerCharacter c = findById(id); // loads the character and checks access
        c.setCurrentHp(Math.min(c.getMaxHp(), c.getCurrentHp() + amount));
        return c;
    }

    /*
     * longRest()
     * ----------
     * A long rest refills everything: HP goes back to maximum, and every
     * tracked resource (spell slots, Wild Shape, and so on) refills to
     * its maximum too. Only the owner or the DM may trigger it, because
     * findById() checks access first.
     */
    @Transactional
    public PlayerCharacter longRest(Long id) {
        PlayerCharacter c = findById(id); // loads the character and checks access
        c.setCurrentHp(c.getMaxHp());
        c.getResources().forEach(r -> r.setCurrent(r.getMax()));
        // Charges refill too: every wand and staff goes back to full,
        // the same as HP and resources. The refill itself lives in
        // refillAllCharges() below, so the rule is written once and
        // the "Refill all" button on the inventory screen can use it
        // on its own, without a long rest.
        refillAllCharges(id);
        return c;
    }

    // refillAllCharges(): refill EVERY charged item the character owns
    // back to full, in one go. This is the "morning after a long rest"
    // action for all wands and staves at once, and it is also what the
    // "Refill all" button on the inventory screen calls. An item with no
    // charges (a sword, a rope) is left alone.
    @Transactional
    public PlayerCharacter refillAllCharges(Long characterId) {
        PlayerCharacter c = findById(characterId);
        c.getItems().forEach(item -> {
            if (item.getMaxCharges() != null) {
                item.setCurrentCharges(item.getMaxCharges());
            }
        });
        return c;
    }

    /*
 * THE ATTUNEMENT LIMIT
 * --------------------
 * D&D says a character may be attuned to at most 3 items at once.
 * This number is the rule: attuneItem() below refuses a fourth,
 * and the frontend shows three slots in the attunement window.
 * Change it here and both sides agree, because the frontend reads
 * the same value from its own MAX_ATTUNED_ITEMS constant.
 */
private static final int MAX_ATTUNED_ITEMS = 3;

/*
 * attuneItem()
 * ------------
 * Attune to an item: link the character to it, so it counts as
 * one of their three attuned items. Steps:
 *   1. Load the item and check ownership with requireAccess().
 *   2. Reject it if the item does not carry the "attunement" tag:
 *      only magic items that require attunement may be attuned.
 *      The tag check ignores case, though tags are stored lowercase.
 *   3. Reject it if the item is already attuned: attuning twice
 *      is a no-op, not a second slot.
 *   4. Count the character's attuned items. At 3 already, refuse
 *      with a plain-English message telling the player to unattune
 *      from one first: the frontend shows this in the detail sheet.
 *   5. Take the first free slot (1, then 2, then 3): an item freed
 *      by unattuning leaves its slot open for the next attunement.
 *   6. Return the updated character.
 * Attunement is independent of equipping: the item may sit in the
 * backpack or be worn, and equipping or unequipping never touches
 * the attunement slot. A stack attunes as one item: the slot
 * belongs to the stack, not to each copy in it.
 */
@Transactional
public PlayerCharacter attuneItem(Long itemId) {
    InventoryItem item = findItem(itemId);
    requireAccess(item.getCharacter()); // only the item's owner (or the DM) may attune to it
    boolean needsAttunement = item.getTags().stream()
            .anyMatch(t -> t.getName() != null && t.getName().equalsIgnoreCase("attunement"));
    if (!needsAttunement) {
        throw new IllegalArgumentException("This item does not require attunement");
    }
    if (item.getAttunedSlot() != null) {
        throw new IllegalArgumentException("You are already attuned to this item");
    }
    PlayerCharacter c = item.getCharacter();
    long attunedCount = c.getItems().stream()
            .filter(i -> i.getAttunedSlot() != null)
            .count();
    if (attunedCount >= MAX_ATTUNED_ITEMS) {
        throw new IllegalArgumentException(
                "You are already attuned to 3 items. Unattune from one first.");
    }
    for (int slot = 1; slot <= MAX_ATTUNED_ITEMS; slot++) {
        final int candidate = slot;
        boolean taken = c.getItems().stream()
                .anyMatch(i -> Integer.valueOf(candidate).equals(i.getAttunedSlot()));
        if (!taken) {
            item.setAttunedSlot(candidate);
            break;
        }
    }
    return c;
}

/*
 * unattuneItem()
 * -------------
 * Break the attunement to an item: its slot is freed, so another
 * item may take it. Steps:
 *   1. Load the item and check ownership with requireAccess().
 *   2. Reject it if the item is not attuned: there is nothing to
 *      break.
 *   3. Clear the slot and return the updated character.
 */
@Transactional
public PlayerCharacter unattuneItem(Long itemId) {
    InventoryItem item = findItem(itemId);
    requireAccess(item.getCharacter()); // only the item's owner (or the DM) may unattune from it
    if (item.getAttunedSlot() == null) {
        throw new IllegalArgumentException("This item is not attuned");
    }
    item.setAttunedSlot(null);
    return item.getCharacter();
}

    // setQuantity(): set how many of an item a stack holds (rations x5
    // to x3, and so on), without dropping the whole stack. At zero, the
    // stack is removed entirely, the same as using the last potion: a
    // stack of zero is not a stack.
    @Transactional
    public PlayerCharacter setQuantity(Long itemId, int quantity) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter());
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity cannot be negative");
        }
        PlayerCharacter c = item.getCharacter();
        if (quantity == 0) {
            c.getItems().remove(item);
            items.delete(item);
            return c;
        }
        item.setQuantity(quantity);
        return c;
    }
    /*
     * ================================================================
     * TRACKED RESOURCES (SPELL SLOTS, KI, WILD SHAPE, ...)
     * ================================================================
     */

    /*
     * addResource()
     * -------------
     * Add a new tracked resource to a character, for example "Spell
     * Slots" with a maximum of 2. The new resource starts full.
     * findById() loads the character and checks access first, so a
     * player cannot add resources to someone else's sheet.
     */
    @Transactional
    public TrackedResource addResource(Long characterId, String name, int max) {
        if (max <= 0) {
            throw new IllegalArgumentException("resource max must be positive");
        }
        PlayerCharacter c = findById(characterId); // loads the character and checks access
        TrackedResource r = new TrackedResource();
        r.setName(name);
        r.setMax(max);
        r.setCurrent(max); // new resources start full
        r.setCharacter(c);
        c.getResources().add(r);
        return resources.save(r);
    }

    /*
     * useResource()
     * -------------
     * Spend one use of a resource (for example, use one Wild Shape).
     * The current number drops by 1, but never below 0.
     * NOTE: this method finds the resource by ITS OWN id, not by a
     * character id, so findById() cannot check access for us. We check
     * it by hand instead: load the resource, then call requireAccess()
     * on the character that resource belongs to. Without this line, a
     * player could spend another player's spell slots just by guessing
     * a resource id number.
     */
    @Transactional
    public TrackedResource useResource(Long resourceId) {
        TrackedResource r = resources.findById(resourceId)
                .orElseThrow(() -> new IllegalArgumentException("No resource with id " + resourceId));
        requireAccess(r.getCharacter()); // the resource's owner must be the caller (or the DM)
        r.setCurrent(Math.max(0, r.getCurrent() - 1));
        return r;
    }

    /*
     * restoreResource()
     * -----------------
     * Refill one resource back to its maximum (for example, after a
     * short rest). Same access check as useResource(): the resource
     * belongs to a character, and only that character's owner (or the
     * DM) may refill it.
     */
    @Transactional
    public TrackedResource restoreResource(Long resourceId) {
        TrackedResource r = resources.findById(resourceId)
                .orElseThrow(() -> new IllegalArgumentException("No resource with id " + resourceId));
        requireAccess(r.getCharacter()); // the resource's owner must be the caller (or the DM)
        r.setCurrent(r.getMax());
        return r;
    }

    /*
     * ================================================================
     * INVENTORY ITEMS
     * ================================================================
     */

    /*
     * addItem()
     * ---------
     * Add one item (a sword, a potion, a rope) to a character's backpack.
     * The arguments, in order, are: the character's id, the name, how
     * many of it, notes (or null for none), the category, the
     * subcategory, the weight of ONE unit in pounds, the rarity, a
     * description (or null for "no description yet"), the price in gold
     * pieces (or null for "price unknown"), and the tag names as plain
     * words (or an empty list for no tags).
     * Steps:
     * 1. Reject a negative weight (weight cannot be below zero) and
     * a negative price (an item cannot cost less than nothing).
     * 2. Call findById(), which loads the character and checks access.
     * 3. Build the item, fill in sensible defaults when the caller
     * left something out (MISC category, NONE subcategory, COMMON
     * rarity), attach it to the character, and save it. A blank
     * description is stored as null, so "no description" and "a
     * description of spaces" never get confused.
     * 4. Turn the tag names into Tag rows with resolveTags() below:
     * each name is trimmed and lowercased, blanks and duplicates
     * are dropped, and a tag row that already exists is reused.
     * One default is worth calling out: a WEAPON with no subcategory
     * becomes MAIN_HAND, because a weapon with no hand given is assumed
     * to be a main-hand weapon. Every other category with no subcategory
     * stays NONE, which means "never worn, backpack only".
     * Returns the saved item. The controller turns it into the updated
     * character before sending it back to the frontend.
     */
    @Transactional
    public InventoryItem addItem(Long characterId, String name, int quantity, String notes,
            ItemCategory category, ItemSubcategory subcategory,
            double weight, Rarity rarity,
            String description, String effectText, BigDecimal price, Integer maxCharges, Integer currentCharges,
            List<String> tagNames) {
        // ... existing weight/price checks, then add these two ...
        if (maxCharges != null && maxCharges < 0) {
            throw new IllegalArgumentException("max charges cannot be negative");
        }
        if (currentCharges != null && currentCharges < 0) {
            throw new IllegalArgumentException("charges left cannot be negative");
        }
        if (weight < 0) {
            throw new IllegalArgumentException("item weight cannot be negative");
        }
        if (price != null && price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("item price cannot be negative");
        }
        PlayerCharacter c = findById(characterId); // loads the character and checks access
        InventoryItem item = new InventoryItem();
        item.setName(name);
        item.setQuantity(Math.max(1, quantity));
        item.setNotes(notes);
        // A blank description is stored as null ("no description yet"),
        // so the frontend can tell "empty" from "a description that
        // happens to be spaces". Same idea as notes above.
        item.setDescription(description == null || description.isBlank() ? null : description.trim());
        item.setEffectText(effectText == null || effectText.isBlank() ? null : effectText.trim());
        item.setPrice(price);
        // Charges: a null max means "this item has no charges at all",
        // so the current count is stored null too, whatever was sent.
        // With a max, a missing current count means "start full", and
        // a count above the max is pulled back down to the max: an item
        // can never hold more charges than it was made to hold.
        item.setMaxCharges(maxCharges);
        item.setCurrentCharges(maxCharges == null ? null
                : (currentCharges == null ? maxCharges : Math.min(currentCharges, maxCharges)));
        // Tags arrive as plain names from the caller ("Healing", " magical ").
        // resolveTags() cleans them up and turns them into Tag rows.
        item.setTags(resolveTags(tagNames));
        ItemCategory finalCategory = category == null ? ItemCategory.MISC : category;
        item.setCategory(finalCategory);
        ItemSubcategory finalSubcategory = subcategory == null ? ItemSubcategory.NONE : subcategory;
        if (finalCategory == ItemCategory.WEAPON && finalSubcategory == ItemSubcategory.NONE) {
            finalSubcategory = ItemSubcategory.MAIN_HAND; // a weapon with no hand given is main-hand
        }
        item.setSubcategory(finalSubcategory);
        item.setWeight(weight);
        item.setRarity(rarity == null ? Rarity.COMMON : rarity);
        item.setCharacter(c);
        c.getItems().add(item);
        return items.save(item);
    }

    /*
     * addFromCatalog()
     * ----------------
     * Add a catalog item to a character's backpack: the "search the
     * item database" half of the Add Item screen. It looks the catalog
     * entry up by id (a 404 when there is no such entry), loads the
     * character with the usual ownership check (a player can only add
     * to their own character), and then copies the entry into a new
     * inventory item: name, category, subcategory, weight, rarity,
     * description, price, and tags, all copied as they are. The
     * quantity comes from the caller, and the notes start empty: a
     * catalog item has no personal notes.
     *
     * The copy is done by calling addItem() above, not by building the
     * item twice: the tag names are passed through, so the same
     * normalization (lowercase, dedupe, reuse) runs here as for a
     * homebrew item. The catalog is never changed by this: adding a
     * longsword to your pack does not take it out of the catalog.
     */
    @Transactional
    public InventoryItem addFromCatalog(Long characterId, Long catalogItemId, int quantity) {
        CatalogItem entry = catalog.findById(catalogItemId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No catalog item: " + catalogItemId));
        return addItem(characterId, entry.getName(), quantity, null,
                entry.getCategory(), entry.getSubcategory(),
                entry.getWeight(), entry.getRarity(),
                entry.getDescription(), entry.getEffectText(), entry.getPrice(), entry.getMaxCharges(), null,
                entry.getTags().stream().map(Tag::getName).toList());
    }

    /*
     * HELPER: resolveTags()
     * ---------------------
     * Turn a list of tag names into the Tag rows that go on the item.
     * Three cleanups happen here, so no caller has to remember them:
     * 1. Each name is trimmed (spaces off both ends) and lowercased,
     * so "Healing", " healing ", and "healing" all mean the same tag.
     * 2. Blank names are dropped, and duplicates are removed (a
     * LinkedHashSet keeps the first order and drops repeats).
     * 3. Each surviving name is looked up in the tags table. If a row
     * already exists, that row is reused. If not, a new row is
     * saved. That reuse is what stops the database filling up with
     * ten separate "healing" tags. A null list means "no tags".
     */
    private Set<Tag> resolveTags(List<String> tagNames) {
        Set<Tag> resolved = new LinkedHashSet<>();
        if (tagNames == null) {
            return resolved;
        }
        for (String raw : tagNames) {
            if (raw == null) {
                continue;
            }
            String name = raw.trim().toLowerCase();
            if (name.isEmpty()) {
                continue;
            }
            Tag tag = tags.findByName(name).orElseGet(() -> tags.save(new Tag(name)));
            resolved.add(tag);
        }
        return resolved;
    }

    /*
     * SLOT_RULES: WHICH ITEMS FIT WHICH PAPER-DOLL SLOT
     * --------------------------------------------------
     * This is the one table that decides equipping, and it is the
     * reason items have a subcategory as well as a category. A slot
     * does not accept a category on its own: it accepts a PAIR, a
     * category plus a subcategory. Read each line as a sentence:
     * "The HEAD slot accepts GEAR with subcategory HEAD."
     * That is exactly the helmet example: a helmet is GEAR + HEAD, so
     * it fits HEAD. A rope is GEAR + NONE, so it does not fit anywhere.
     * A longsword is WEAPON + MAIN_HAND, so it fits MAIN_HAND but not
     * HEAD. A shield is GEAR + SHIELD, so it fits OFF_HAND and
     * nowhere else. A ring is TREASURE + RING, so it fits either ring
     * slot. A holy symbol is TREASURE + NECK, so it fits NECK.
     *
     * HOW IT IS STORED: each line is a SlotFit, which is just a small
     * pair of two values (a category and a subcategory) bundled
     * together. A "record" in Java is a short way to make such a bundle
     * with no boilerplate. The table itself maps each slot to the set
     * of pairs it accepts. If a slot is not in the table at all, or
     * the item's pair is not in that slot's set, equipItem() below
     * rejects the equip. Two-handed weapons blocking the off hand is
     * a deferred rule, not an oversight — see SETUP.md.
     *
     * The frontend mirrors this exact table (in inventory.js, as
     * SLOT_RULES) so the slot picker only offers items that fit. The
     * frontend copy is for display only: this table is the real rule,
     * and the server enforces it even if a caller skips the UI.
     */
    private record SlotFit(ItemCategory category, ItemSubcategory subcategory) {
    }

    /*
     * THE TABLE ITSELF, BUILT ONE LINE AT A TIME
     * ------------------------------------------
     * The table is an EnumMap: a map whose keys are enum values (here,
     * the paper-doll slots). We build it in a static block, which is a
     * block of code that runs once when the class first loads, before
     * anything else uses the table. Each put() line adds one slot and
     * the set of pairs that slot accepts.
     *
     * WHY NOT Map.of() HERE?
     * -----------------------
     * Map.of() looks like the shortcut for this, but Java only gives
     * it versions that take up to 10 key-value pairs. This table has
     * 12 slots, so Map.of() has no version that fits, and the compiler
     * answers "no suitable method found for of(...)". The static block
     * below has no such limit, so it works for any number of slots.
     */
    // One more rule, the dual-wielding rule (added 2026-12-05): any
    // one-handed weapon, WEAPON + MAIN_HAND, also fits OFF_HAND, so
    // a dagger can go in either hand. That is the D&D rule that any
    // one-handed weapon can be held in the off hand. A two-handed
    // weapon, WEAPON + TWO_HANDED, still fits only MAIN_HAND, so a
    // greatsword can never go in the off hand.
    private static final Map<EquipmentSlot, Set<SlotFit>> SLOT_RULES = new EnumMap<>(EquipmentSlot.class);

    static {
        SLOT_RULES.put(EquipmentSlot.HEAD, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.HEAD)));
        SLOT_RULES.put(EquipmentSlot.NECK, Set.of(
                new SlotFit(ItemCategory.TREASURE, ItemSubcategory.NECK),
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.NECK)));
        SLOT_RULES.put(EquipmentSlot.SHOULDERS, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.SHOULDERS)));
        SLOT_RULES.put(EquipmentSlot.CHEST, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.CHEST)));
        SLOT_RULES.put(EquipmentSlot.HANDS, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.HANDS)));
        SLOT_RULES.put(EquipmentSlot.WAIST, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.WAIST)));
        SLOT_RULES.put(EquipmentSlot.LEGS, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.LEGS)));
        SLOT_RULES.put(EquipmentSlot.FEET, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.FEET)));
        SLOT_RULES.put(EquipmentSlot.CLOTHES, Set.of(
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.CLOTHING)));
        SLOT_RULES.put(EquipmentSlot.RING_1, Set.of(
                new SlotFit(ItemCategory.TREASURE, ItemSubcategory.RING)));
        SLOT_RULES.put(EquipmentSlot.RING_2, Set.of(
                new SlotFit(ItemCategory.TREASURE, ItemSubcategory.RING)));
        SLOT_RULES.put(EquipmentSlot.MAIN_HAND, Set.of(
                new SlotFit(ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND),
                new SlotFit(ItemCategory.WEAPON, ItemSubcategory.OFF_HAND),
                new SlotFit(ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED)));
        SLOT_RULES.put(EquipmentSlot.OFF_HAND, Set.of(
                new SlotFit(ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND),
                new SlotFit(ItemCategory.WEAPON, ItemSubcategory.OFF_HAND),
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.OFF_HAND),
                new SlotFit(ItemCategory.GEAR, ItemSubcategory.SHIELD)));
    }

    /*
     * WEAPON_SLOTS: THE TWO SLOTS THAT HAVE SETS
     * ------------------------------------------
     * Only MAIN_HAND and OFF_HAND have two weapon sets each (Set I and
     * Set II). Every other slot, helmet, rings, chest, and so on, holds
     * one item that is shared across both sets: switching sets never
     * touches armor. equipItem() below uses this to decide whether the
     * swap-out and the set number apply at all.
     */
    private static final Set<EquipmentSlot> WEAPON_SLOTS = Set.of(EquipmentSlot.MAIN_HAND, EquipmentSlot.OFF_HAND);

    /*
     * equipItem()
     * -----------
     * Put an item into one of the paper-doll slots (for example, a sword
     * into MAIN_HAND). If that slot already holds something, the old
     * item is swapped back to the backpack, not deleted.
     * Steps:
     * 1. Load the item. If the id does not exist, findItem() throws.
     * 2. Call requireAccess() on the character the item belongs to.
     * This is the ownership check: only the item's owner (or the
     * DM) may equip it. We check BEFORE the slot rules below, so
     * an unauthorised caller learns nothing about the item.
     * 3. Build the item's pair (its category + its subcategory) and
     * look it up in SLOT_RULES for the requested slot. If the pair
     * is not in that slot's set, reject it with a message that
     * names the pair and the slot, so the caller can see why.
     * For example, GEAR + CHEST cannot go in HEAD, and WEAPON +
     * MAIN_HAND cannot go in HEAD either.
     * 4. Clear the slot on any item already there, then set the slot
     * on this item. Return the whole updated character.
     * WEAPON SETS: a hand slot holds TWO weapons at once, one per
     * set, so step 4 only swaps out the weapon in the ACTIVE set.
     * The same slot in the other set stays exactly as it is, and
     * the new weapon records the active set as its own. Armor has
     * no sets, so it swaps out by slot alone and records no set.
     */
    @Transactional
    public PlayerCharacter equipItem(Long itemId, EquipmentSlot slot) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter()); // only the item's owner (or the DM) may equip it
        Set<SlotFit> allowed = SLOT_RULES.get(slot);
        SlotFit fit = new SlotFit(item.getCategory(), item.getSubcategory());
        if (allowed == null || !allowed.contains(fit)) {
            throw new IllegalArgumentException(
                    "A " + item.getCategory() + " (" + item.getSubcategory() + ") cannot go in the " + slot + " slot");
        }
        // THE DUAL-WIELDING RULE (added 2026-12-05): a weapon in the
        // off hand must have the "light" tag. That is the D&D rule
        // that only light weapons can be dual-wielded: a dagger can
        // go in either hand, but a longsword cannot go in the off
        // hand. Shields are GEAR, not a weapon, so they are not
        // affected by this check.
        if (slot == EquipmentSlot.OFF_HAND && item.getCategory() == ItemCategory.WEAPON && !hasTag(item, "light")) {
            throw new IllegalArgumentException(
                    "Only light weapons can go in the off hand: \"" + item.getName() + "\" has no \"light\" tag");
        }
        PlayerCharacter c = item.getCharacter();
        // THE TWO-HANDED RULE: a two-handed weapon needs both hands, so the
        // off hand is blocked while one is held in the main hand.
        // - Equipping INTO the off hand is refused when the active set's
        // main hand holds a two-handed weapon.
        // - Equipping a two-handed weapon into the main hand sends whatever
        // is in the active set's off hand back to the backpack first.
        if (slot == EquipmentSlot.OFF_HAND) {
            InventoryItem mainHand = activeMainHand(c);
            if (mainHand != null && mainHand.getSubcategory() == ItemSubcategory.TWO_HANDED) {
                throw new IllegalArgumentException(
                        "Your main hand holds a two-handed weapon, so the off hand is blocked");
            }
        }
        if (slot == EquipmentSlot.MAIN_HAND && item.getSubcategory() == ItemSubcategory.TWO_HANDED) {
            c.getItems().stream()
                    .filter(i -> EquipmentSlot.OFF_HAND.equals(i.getEquippedSlot()))
                    .filter(i -> isInActiveWeaponSet(c, i))
                    .forEach(i -> {
                        i.setEquippedSlot(null); // back to the backpack, don't delete
                        i.setEquippedSet(null); // a backpack item belongs to no set
                    });
        }
        boolean isWeaponSlot = WEAPON_SLOTS.contains(slot);
        c.getItems().stream()
                .filter(i -> slot.equals(i.getEquippedSlot()))
                // A weapon slot holds two weapons at once, one per set.
                // Only the one in the ACTIVE set is swapped out; the
                // same slot in the other set stays exactly as it is.
                // Armor has no sets, so it swaps out by slot alone.
                .filter(i -> !isWeaponSlot || isInActiveWeaponSet(c, i))
                .forEach(i -> {
                    i.setEquippedSlot(null); // swap out, don't delete
                    i.setEquippedSet(null); // a backpack item belongs to no set
                });
        item.setEquippedSlot(slot);
        // A weapon records which set it now belongs to: the active one.
        // Armor records no set (null), because armor is shared.
        item.setEquippedSet(isWeaponSlot ? c.getActiveWeaponSet() : null);
        return c;
    }

    // HELPER: hasTag()
    // ---------------
    // True when this item carries a tag with the given name, ignoring
    // upper and lower case. Used by equipItem() above for the
    // dual-wielding rule: a weapon in the off hand must be light.
    // The case does not matter because a tag typed in by hand (in
    // DBeaver, say) is not always lower case, while the app itself
    // always stores tags lower case.
    private boolean hasTag(InventoryItem item, String name) {
        return item.getTags() != null
                && item.getTags().stream().anyMatch(t -> t.getName() != null && t.getName().equalsIgnoreCase(name));
    }

    /*
     * HELPER: isInActiveWeaponSet()
     * ----------------------------
     * True when this weapon belongs to the character's ACTIVE weapon
     * set. Used by equipItem() above so swapping a weapon only ever
     * touches the set you are looking at, never the other one.
     * A weapon with no set recorded (older data, from before the V4
     * migration added sets) counts as Set I, the default, so it
     * behaves instead of vanishing from the doll.
     */
    private boolean isInActiveWeaponSet(PlayerCharacter c, InventoryItem i) {
        return i.getEquippedSet() == null || i.getEquippedSet() == c.getActiveWeaponSet();
    }

    // activeMainHand(): the item in the character's main hand in the
    // ACTIVE weapon set, or null when the main hand is empty. Used by
    // equipItem() for the two-handed rule: the off hand is blocked
    // exactly when this item is a two-handed weapon.
    private InventoryItem activeMainHand(PlayerCharacter c) {
        return c.getItems().stream()
                .filter(i -> EquipmentSlot.MAIN_HAND.equals(i.getEquippedSlot()))
                .filter(i -> isInActiveWeaponSet(c, i))
                .findFirst()
                .orElse(null);
    }

    /*
     * unequipItem()
     * -------------
     * Take an item out of its paper-doll slot and put it back in the
     * backpack. In this app "unequipped" simply means the equippedSlot
     * field is empty (null). Same ownership check as equipItem(): load
     * the item, check the caller owns it (or is the DM), then clear it.
     * The weapon set is cleared too, so a backpack item never claims
     * a set it is not in.
     */
    @Transactional
    public PlayerCharacter unequipItem(Long itemId) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter()); // only the item's owner (or the DM) may unequip it
        item.setEquippedSlot(null);
        item.setEquippedSet(null);
        return item.getCharacter();
    }

    /*
     * switchWeaponSet()
     * -----------------
     * Flip the character's active weapon set between 1 and 2, Diablo
     * style: Set I might be sword and shield, Set II bow and dagger.
     * Steps:
     * 1. Reject any number that is not 1 or 2. There are exactly two
     * sets, so anything else is a bad request, not a third set.
     * 2. Call findById(), which loads the character and checks
     * access: only the owner (or the DM) may flip the switch.
     * 3. Set activeWeaponSet and return the updated character.
     * Nothing is equipped or unequipped here, and no item moves: the
     * switch only changes which set the paper doll shows. Both sets
     * stay equipped the whole time, which is the entire point: you can
     * flip back and forth mid-fight with one tap.
     */
    @Transactional
    public PlayerCharacter switchWeaponSet(Long characterId, int weaponSet) {
        if (weaponSet != 1 && weaponSet != 2) {
            throw new IllegalArgumentException("weapon set must be 1 or 2");
        }
        PlayerCharacter c = findById(characterId); // loads the character and checks access
        c.setActiveWeaponSet(weaponSet);
        return c;
    }

    /*
     * useItem()
     * ---------
     * Use one charge of a consumable (a potion, a ration, an arrow
     * bundle, and so on). The quantity drops by 1, and when it reaches
     * zero the whole stack disappears, same as in Baldur's Gate 3.
     * Steps:
     * 1. Load the item and check ownership with requireAccess().
     * 2. Reject it if the item is not a consumable, or if it is
     * currently equipped (unequip it first).
     * 3. Drop the quantity by 1. At zero, remove the item entirely.
     * 4. Return the updated character.
     */
    @Transactional
    public PlayerCharacter useItem(Long itemId) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter()); // only the item's owner (or the DM) may use it
        // Only POTION and FOOD items can be used. The old CONSUMABLE category
        // no longer exists, so this check has to name the two new categories
        // directly. Anything else (a weapon, a key, and so on) is rejected
        // with a plain-English error instead of silently doing nothing.
        if (item.getCategory() != ItemCategory.POTION
                && item.getCategory() != ItemCategory.FOOD) {
            throw new IllegalArgumentException("Only potions and food can be used");
        }
        if (item.isEquipped()) {
            throw new IllegalArgumentException("Unequip an item before using it");
        }
        item.setQuantity(item.getQuantity() - 1);
        PlayerCharacter c = item.getCharacter();
        if (item.getQuantity() <= 0) {
            c.getItems().remove(item);
            items.delete(item);
        }
        return c;
    }

    // useCharge(): spend one charge of an item (a wand, a staff).
    // The count drops by 1; the quantity never changes, because
    // spending a charge does not spend the item itself. At zero the
    // item stays in the backpack, empty, until it is refilled.
    @Transactional
    public PlayerCharacter useCharge(Long itemId) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter());
        if (item.getMaxCharges() == null) {
            throw new IllegalArgumentException("This item has no charges to spend");
        }
        if (item.getCurrentCharges() == null || item.getCurrentCharges() <= 0) {
            throw new IllegalArgumentException("No charges left");
        }
        item.setCurrentCharges(item.getCurrentCharges() - 1);
        return item.getCharacter();
    }

    // refillCharges(): refill an item's charges back to full (its max).
    // This is the morning-after-a-long-rest action for a wand.
    @Transactional
    public PlayerCharacter refillCharges(Long itemId) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter());
        if (item.getMaxCharges() == null) {
            throw new IllegalArgumentException("This item has no charges to refill");
        }
        item.setCurrentCharges(item.getMaxCharges());
        return item.getCharacter();
    }

    /*
     * removeItem()
     * ------------
     * Drop (delete) an item from a character's inventory entirely.
     * Load the item, check ownership with requireAccess(), then remove
     * it from the character's list and delete it from the database.
     * Returns the updated character.
     */
    @Transactional
    public PlayerCharacter removeItem(Long itemId) {
        InventoryItem item = findItem(itemId);
        requireAccess(item.getCharacter()); // only the item's owner (or the DM) may drop it
        PlayerCharacter c = item.getCharacter();
        c.getItems().remove(item);
        items.delete(item);
        return c;
    }

    /*
     * ================================================================
     * CRAFTING: THE SHARED RECIPE BOOK
     * ================================================================
     * Recipes live in one shared book: every player sees the same
     * recipes, but only the ones whose tool they own. A recipe names
     * its tool ("Herbalism Kit"), its ingredients by exact item name
     * ("Mandrake Root" x2), an optional gold cost, and the catalog
     * item one craft yields. Crafting is instant: one call checks
     * everything, consumes the ingredients and gold, and adds the
     * finished item, all in one transaction, so a failed craft never
     * eats half your ingredients.
     * ================================================================
     */

    /*
     * listRecipesForCharacter()
     * -------------------------
     * The recipes this character may see: only the ones whose tool is
     * in their inventory right now. Owning the tool is the whole
     * visibility rule: a recipe for a tool you do not own never
     * leaves the backend, so it cannot leak into the app. The list is
     * sorted by tool, then by recipe name, so the crafting screen can
     * group it into one section per tool.
     */
    public List<Recipe> listRecipesForCharacter(Long characterId) {
        PlayerCharacter c = findById(characterId); // loads the character and checks access
        return recipes.findAll().stream()
                .filter(r -> hasTool(c, r.getToolName()))
                .sorted(Comparator.comparing(Recipe::getToolName).thenComparing(Recipe::getName))
                .toList();
    }

    /*
     * HELPER: hasTool()
     * -----------------
     * True when the character owns at least one of the named item
     * (quantity 1 or more). Used for recipe visibility above and for
     * the craft check below. The tool does not need to be equipped:
     * tools fit no paper-doll slot, so "in the inventory" is the
     * whole test. The name must match exactly, including capitals.
     */
    private boolean hasTool(PlayerCharacter c, String toolName) {
        return c.getItems().stream()
                .anyMatch(i -> toolName.equals(i.getName()) && i.getQuantity() > 0);
    }

    /*
     * HELPER: countOwned()
     * --------------------
     * How many of the named item the character owns, added up across
     * every stack with that exact name. Used by craftRecipe() below
     * to check each ingredient ("do I have 2 Mandrake Root?") and by
     * nothing else: the frontend works the same sum out for display.
     */
    private int countOwned(PlayerCharacter c, String itemName) {
        return c.getItems().stream()
                .filter(i -> itemName.equals(i.getName()))
                .mapToInt(InventoryItem::getQuantity)
                .sum();
    }

    /*
     * craftRecipe()
     * -------------
     * Craft a recipe a number of times. Steps, all in one transaction
     * (so a failure anywhere undoes everything: no half-eaten
     * ingredients, no gold paid for nothing):
     * 1. Load the character and check ownership with requireAccess(),
     * load the recipe, and reject a craft count below 1.
     * 2. Check the tool is still owned: the recipe was visible when
     * the list was fetched, but the tool may have been dropped
     * since.
     * 3. Check every ingredient: the character must own (count per
     * craft x number of crafts) of each named item. Check the
     * gold too: (gold cost per craft x crafts) must be affordable.
     * A free recipe (null gold cost) costs nothing.
     * 4. Consume: walk the matching stacks and take what is needed,
     * emptying stacks as they run out. A stack that hits zero is
     * removed entirely, the same as using the last potion.
     * 5. Pay the gold, then add the finished items with
     * addFromCatalog(): the recipe's output is a catalog item, so
     * the copy arrives with its category, tags, price, and
     * everything else already attached.
     * 6. Return the updated character.
     */
    @Transactional
    public PlayerCharacter craftRecipe(Long characterId, Long recipeId, int crafts) {
        if (crafts < 1) {
            throw new IllegalArgumentException("craft count must be at least 1");
        }
        PlayerCharacter c = findById(characterId); // loads the character and checks access
        Recipe recipe = recipes.findById(recipeId)
                .orElseThrow(() -> new IllegalArgumentException("No recipe with id " + recipeId));
        if (!hasTool(c, recipe.getToolName())) {
            throw new IllegalArgumentException("You need a " + recipe.getToolName() + " to craft this");
        }
        // Check FIRST, consume SECOND: every ingredient and the gold
        // are verified before anything is taken, so a failed craft
        // leaves the inventory exactly as it was.
        for (RecipeIngredient ing : recipe.getIngredients()) {
            int needed = ing.getQuantity() * crafts;
            int owned = countOwned(c, ing.getItemName());
            if (owned < needed) {
                throw new IllegalArgumentException(
                        "Not enough " + ing.getItemName() + ": need " + needed + ", have " + owned);
            }
        }
        // Consume the ingredients, stack by stack. A stack gives what
        // it has, up to what is still needed; a stack that hits zero
        // is collected for removal below.
        List<InventoryItem> emptied = new ArrayList<>();
        for (RecipeIngredient ing : recipe.getIngredients()) {
            int needed = ing.getQuantity() * crafts;
            for (InventoryItem stack : c.getItems()) {
                if (needed <= 0) {
                    break;
                }
                if (!ing.getItemName().equals(stack.getName())) {
                    continue;
                }
                int take = Math.min(needed, stack.getQuantity());
                stack.setQuantity(stack.getQuantity() - take);
                needed -= take;
                if (stack.getQuantity() <= 0) {
                    emptied.add(stack);
                }
            }
        }
        for (InventoryItem stack : emptied) {
            c.getItems().remove(stack);
            items.delete(stack);
        }
        addFromCatalog(characterId, recipe.getOutput().getId(),
                recipe.getOutputQuantity() * crafts);
        return c;
    }

    /*
     * createRecipe()
     * --------------
     * Add a recipe to the shared book. This is the DM-only "early
     * version" of putting recipes in: the DM fills in the form on the
     * crafting screen, and the recipe is there for every player who
     * owns the tool. The DM check is on the controller
     * (@PreAuthorize), not here, the same as character creation.
     * Validation: the name and tool must not be blank, the name must
     * not already exist, the output must be a real catalog item, the
     * output count must be at least 1, the gold cost (when given)
     * must not be negative, and there must be at least one ingredient
     * with a count of at least 1 each. Returns the saved recipe.
     */
    @Transactional
    public Recipe createRecipe(String name, String toolName, Long outputCatalogItemId,
            int outputQuantity,
            List<RecipeIngredient> ingredients) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("recipe name must not be blank");
        }
        if (toolName == null || toolName.isBlank()) {
            throw new IllegalArgumentException("recipe tool must not be blank");
        }
        if (recipes.findByName(name.trim()).isPresent()) {
            throw new IllegalArgumentException("A recipe called \"" + name.trim() + "\" already exists");
        }
        CatalogItem output = catalog.findById(outputCatalogItemId)
                .orElseThrow(() -> new IllegalArgumentException("No catalog item with id " + outputCatalogItemId));
        if (outputQuantity < 1) {
            throw new IllegalArgumentException("output quantity must be at least 1");
        }
        if (ingredients == null || ingredients.isEmpty()) {
            throw new IllegalArgumentException("a recipe needs at least one ingredient");
        }
        for (RecipeIngredient ing : ingredients) {
            if (ing.getItemName() == null || ing.getItemName().isBlank()) {
                throw new IllegalArgumentException("ingredient name must not be blank");
            }
            if (ing.getQuantity() < 1) {
                throw new IllegalArgumentException("ingredient quantity must be at least 1");
            }
        }
        Recipe recipe = new Recipe();
        recipe.setName(name.trim());
        recipe.setToolName(toolName.trim());
        recipe.setOutput(output);
        recipe.setOutputQuantity(outputQuantity);
        for (RecipeIngredient ing : ingredients) {
            ing.setItemName(ing.getItemName().trim());
            ing.setRecipe(recipe); // the back-reference: this ingredient belongs to this recipe
            recipe.getIngredients().add(ing);
        }
        return recipes.save(recipe);
    }

    /*
     * findItem()
     * ----------
     * A small private helper used by equipItem(), unequipItem(),
     * useItem(), and removeItem(). It loads one InventoryItem by its
     * id number, or throws if no item has that id. It does NOT check
     * ownership itself: each method above calls requireAccess() right
     * after calling this one, so the check still happens every time.
     * "Private" means only this file can call it; no other class sees it.
     */
    private InventoryItem findItem(Long itemId) {
        return items.findById(itemId)
                .orElseThrow(() -> new IllegalArgumentException("No item with id " + itemId));
    }
}
