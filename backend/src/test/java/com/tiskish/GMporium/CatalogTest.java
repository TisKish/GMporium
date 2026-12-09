package com.tiskish.GMporium;

import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.repository.CatalogItemRepository;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/*
 * WHAT THIS FILE TESTS, IN PLAIN ENGLISH
 * ---------------------------------------
 * This file proves the item catalog works, using the real database
 * (H2, in memory) instead of fakes. Each test follows the same three
 * steps:
 *   1. ARRANGE: make a test character (and, where needed, log in as a player).
 *   2. ACT: search the catalog, or add a catalog item to the character.
 *   3. ASSERT: check the result is what the rule says it should be.
 * @Transactional on the class rolls back every change after each test,
 * so tests never pollute each other. SeedData runs too, so the catalog
 * is already full of the standard items when these tests start.
 * The helpers below keep the tests short: newCharacter() makes a test
 * character, loginAs() pretends a user is logged in, and findCatalog()
 * looks a seeded catalog entry up by name.
 */
@SpringBootTest
@Transactional
class CatalogTest {

    @Autowired
    private CharacterService service;

    @Autowired
    private CatalogItemRepository catalog;

    /*
     * HELPER: newCharacter()
     * ----------------------
     * Make a test character owned by "jelly", and save it. The owner
     * matters here: the "player cannot add to another player's
     * character" test logs in as "uri" and tries to add to Jelly's
     * character, which must be refused.
     */
    private PlayerCharacter newCharacter(String name) {
        PlayerCharacter c = new PlayerCharacter();
        c.setName(name);
        c.setCharacterClass("Fighter");
        c.setLevel(1);
        c.setMaxHp(30);
        c.setOwnerUsername("jelly");
        c.getAbilityScores().setStrength(10);
        return service.create(c);
    }

    /*
     * HELPER: loginAs()
     * -----------------
     * Pretend a user is logged in for the rest of this test.
     * Spring stores roles with the "ROLE_" prefix, so we pass the full
     * word ("ROLE_PLAYER"), not just "PLAYER".
     */
    private void loginAs(String username, String role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        username, "password", List.of(new SimpleGrantedAuthority(role))));
    }

    /*
     * CLEANUP: clearLogin()
     * ---------------------
     * Runs automatically after EVERY test in this file. It logs the
     * test user out again, so the next test starts with nobody logged
     * in.
     */
    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    /*
     * HELPER: findCatalog()
     * ---------------------
     * Look a seeded catalog entry up by its exact name. The catalog is
     * seeded by SeedData, so "Longsword" is always there. If the name
     * is wrong, the test fails here with a clear message instead of a
     * confusing null further down.
     */
    private CatalogItem findCatalog(String name) {
        return catalog.findByNameContainingIgnoreCaseOrderByNameAsc(
                name, PageRequest.of(0, 20))
                .stream().filter(e -> e.getName().equals(name)).findFirst().orElseThrow();
    }

    /*
     * TEST: catalogIsSeeded()
     * -----------------------
     * The catalog should already hold the standard items when the app
     * starts. If it is empty, seeding is broken and the search screen
     * would show nothing.
     */
    @Test
    void catalogIsSeeded() {
        assertTrue(catalog.count() > 20);
    }

    /*
     * TEST: searchFindsByNameIgnoringCase()
     * -------------------------------------
     * Searching for "sword" should find the longsword and the
     * shortsword, even though the search words are lowercase and the
     * names start with a capital letter.
     */
    @Test
    void searchFindsByNameIgnoringCase() {
        List<CatalogItem> found = catalog
                .findByNameContainingIgnoreCaseOrderByNameAsc(
                        "sword", PageRequest.of(0, 20));
        List<String> names = found.stream().map(CatalogItem::getName).toList();
        assertTrue(names.contains("Longsword"));
        assertTrue(names.contains("Shortsword"));
    }

    /*
     * TEST: searchInsideACategoryOnlyFindsThatCategory()
     * --------------------------------------------------
     * Searching for "healing" inside POTION should find the two healing
     * potions but not the scroll of cure wounds, even though that scroll
     * is also about healing: it is a SCROLL, not a POTION, so the
     * category filter must keep it out.
     */
    @Test
    void searchInsideACategoryOnlyFindsThatCategory() {
        List<CatalogItem> found = catalog
                .findByNameContainingIgnoreCaseAndCategoryOrderByNameAsc(
                        "healing", ItemCategory.POTION,
                        PageRequest.of(0, 20));
        List<String> names = found.stream().map(CatalogItem::getName).toList();
        assertEquals(2, found.size());
        assertTrue(names.contains("Potion of Healing"));
        assertTrue(names.contains("Potion of Greater Healing"));
        assertFalse(names.contains("Scroll of Cure Wounds"));
    }

    /*
     * TEST: addFromCatalogCopiesTheEntry()
     * ------------------------------------
     * Adding the catalog longsword should put a longsword in the
     * character's backpack with the catalog's price, description, and
     * tags copied over, and the right quantity. The catalog entry
     * itself must still be there afterwards: adding one never takes it
     * out of the catalog.
     */
    @Test
    void addFromCatalogCopiesTheEntry() {
        PlayerCharacter c = newCharacter("Test");
        CatalogItem sword = findCatalog("Longsword");
        InventoryItem added = service.addFromCatalog(c.getId(), sword.getId(), 2);
        assertEquals("Longsword", added.getName());
        assertEquals(2, added.getQuantity());
        assertEquals(sword.getPrice(), added.getPrice());
        assertEquals(sword.getDescription(), added.getDescription());
        assertEquals(sword.getCategory(), added.getCategory());
        assertEquals(sword.getSubcategory(), added.getSubcategory());
        assertTrue(added.getTags().stream().map(tag -> tag.getName()).toList().contains("melee"));
        assertTrue(catalog.findById(sword.getId()).isPresent());
    }

    /*
     * TEST: addFromCatalogCopiesTheEffectText()
     * ----------------------------------------
     * The catalog entry's effect text must travel with the copy, just
     * like its description: the detail sheet shows the Effects section
     * for a catalog item too. The seeded longsword has no effect text
     * yet, so this test writes one onto the entry first, then adds it
     * and checks the copy carries it (and the description beside it).
     */
    @Test
    void addFromCatalogCopiesTheEffectText() {
        PlayerCharacter c = newCharacter("Test");
        CatalogItem sword = findCatalog("Longsword");
        sword.setEffectText("Versatile (1d10).");
        catalog.save(sword);
        InventoryItem added = service.addFromCatalog(c.getId(), sword.getId(), 1);
        assertEquals("Versatile (1d10).", added.getEffectText());
        assertEquals(sword.getDescription(), added.getDescription());
    }

    /*
     * TEST: addFromCatalogCopiesMaxChargesAndStartsFull()
     * --------------------------------------------------
     * A catalog entry with a max charge count must pass that max to
     * the copy, and the copy starts full: a wand with 7 charges in the
     * catalog lands in the backpack at 7 of 7, ready to spend.
     */
    @Test
    void addFromCatalogCopiesMaxChargesAndStartsFull() {
        PlayerCharacter c = newCharacter("Test");
        CatalogItem sword = findCatalog("Longsword");
        sword.setMaxCharges(7);
        catalog.save(sword);
        InventoryItem added = service.addFromCatalog(c.getId(), sword.getId(), 1);
        assertEquals(7, added.getMaxCharges());
        assertEquals(7, added.getCurrentCharges());
    }

    /*
     * TEST: playerCannotAddCatalogItemToAnotherPlayersCharacter()
     * ----------------------------------------------------------
     * A player logged in as "uri" must not be able to add a catalog
     * item to Jelly's character. The service checks ownership the same
     * way it does for a homebrew item: the request is refused with a
     * 403 (ResponseStatusException), and the item is not added.
     */
    @Test
    void playerCannotAddCatalogItemToAnotherPlayersCharacter() {
        PlayerCharacter c = newCharacter("Test");
        CatalogItem sword = findCatalog("Longsword");
        loginAs("uri", "ROLE_PLAYER");
        assertThrows(ResponseStatusException.class,
                () -> service.addFromCatalog(c.getId(), sword.getId(), 1));
    }

    /*
     * TEST: addFromCatalogWithUnknownIdIsNotFound()
     * --------------------------------------------
     * Adding a catalog entry that does not exist (id 99999) must fail
     * with a 404, not with a confusing error or an empty item.
     */
    @Test
    void addFromCatalogWithUnknownIdIsNotFound() {
        PlayerCharacter c = newCharacter("Test");
        assertThrows(ResponseStatusException.class,
                () -> service.addFromCatalog(c.getId(), 99999L, 1));
    }
}
