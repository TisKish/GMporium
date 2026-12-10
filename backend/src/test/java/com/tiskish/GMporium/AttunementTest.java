package com.tiskish.GMporium;

import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
 * This file proves attunement works, using the real database (H2, in
 * memory) instead of fakes. Each test follows the same three steps:
 *   1. ARRANGE: make a test character owned by "jelly" and give them
 *      items, some carrying the "attunement" tag and some not.
 *   2. ACT: attune to an item, or unattune from one.
 *   3. ASSERT: check the attunement slot is what the rule says it
 *      should be.
 * @Transactional on the class rolls back every change after each test,
 * so tests never pollute each other.
 * The helpers below keep the tests short: newCharacter() makes a test
 * character, loginAs() pretends a user is logged in, and giveItem()
 * puts an item in the character's backpack, with the tag list given.
 */
@SpringBootTest
@Transactional
class AttunementTest {

    @Autowired
    private CharacterService service;

    /*
     * HELPER: newCharacter()
     * ----------------------
     * Make a test character owned by "jelly", and save it. The owner
     * matters here: the "another player cannot attune" test logs in as
     * "uri" and tries to attune on Jelly's character, which must be
     * refused.
     */
    private PlayerCharacter newCharacter(String name) {
        PlayerCharacter c = new PlayerCharacter();
        c.setName(name);
        c.setCharacterClass("Druid");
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
     * SETUP: log in as Jelly
     * ----------------------
     * Every test starts logged in as the character's owner, so the
     * ownership check passes. The "another player" test logs in as
     * someone else afterwards.
     */
    @BeforeEach
    void loginAsJelly() {
        loginAs("jelly", "ROLE_PLAYER");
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
     * HELPER: giveItem()
     * ------------------
     * Put an item in the character's backpack, by name, count, and tag
     * list. The category and weight do not matter for attunement
     * (matching is by tag only), so they are fixed to TREASURE and 0.
     * Returns the created stack, so tests can attune to it.
     */
    private InventoryItem giveItem(Long characterId, String name, int quantity, List<String> tags) {
        return service.addItem(characterId, name, quantity, null,
                ItemCategory.TREASURE, ItemSubcategory.NONE, 0, Rarity.COMMON,
                null, null, null, null, null, tags);
    }

    /*
     * HELPER: attunedCount()
     * ----------------------
     * How many items the character is attuned to right now: the items
     * with an attunement slot filled in. Zero when none are attuned.
     */
    private long attunedCount(PlayerCharacter c) {
        return c.getItems().stream()
                .filter(i -> i.getAttunedSlot() != null)
                .count();
    }

    /*
     * TEST: attuneItemAttunesTaggedItem()
     * ----------------------------------
     * Attuning to an item carrying the "attunement" tag takes the
     * first attunement slot (1), and the character has one attuned
     * item afterwards.
     */
    @Test
    void attuneItemAttunesTaggedItem() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem cloak = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));

        PlayerCharacter updated = service.attuneItem(cloak.getId());

        InventoryItem attuned = updated.getItems().stream()
                .filter(i -> i.getId().equals(cloak.getId())).findFirst().orElseThrow();
        assertEquals(1, attuned.getAttunedSlot());
        assertEquals(1, attunedCount(updated));
    }

    /*
     * TEST: attuneSecondItemTakesNextSlot()
     * ------------------------------------
     * Attuning a second tagged item takes the next free slot (2), not
     * slot 1 again: each attuned item holds a different slot.
     */
    @Test
    void attuneSecondItemTakesNextSlot() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem first = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));
        InventoryItem second = giveItem(c.getId(), "Ring of Protection", 1, List.of("attunement"));
        service.attuneItem(first.getId());

        PlayerCharacter updated = service.attuneItem(second.getId());

        InventoryItem attuned = updated.getItems().stream()
                .filter(i -> i.getId().equals(second.getId())).findFirst().orElseThrow();
        assertEquals(2, attuned.getAttunedSlot());
        assertEquals(2, attunedCount(updated));
    }

    /*
     * TEST: attuneItemWithoutTagIsRejected()
     * -------------------------------------
     * An item without the "attunement" tag cannot be attuned: a plain
     * sword has no attunement to offer, so the call is refused and
     * nothing is attuned.
     */
    @Test
    void attuneItemWithoutTagIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem sword = giveItem(c.getId(), "Longsword", 1, List.of());

        assertThrows(IllegalArgumentException.class,
                () -> service.attuneItem(sword.getId()));
        assertEquals(0, attunedCount(service.findById(c.getId())));
    }

    /*
     * TEST: attuneItemAlreadyAttunedIsRejected()
     * -----------------------------------------
     * Attuning to the same item twice is refused: the item already
     * holds a slot, so a second attunement would be a second slot
     * for the same item.
     */
    @Test
    void attuneItemAlreadyAttunedIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem cloak = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));
        service.attuneItem(cloak.getId());

        assertThrows(IllegalArgumentException.class,
                () -> service.attuneItem(cloak.getId()));
        assertEquals(1, attunedCount(service.findById(c.getId())));
    }

    /*
     * TEST: attuneFourthItemIsRejected()
     * ----------------------------------
     * A character may be attuned to at most 3 items. With three
     * already attuned, a fourth is refused with the "unattune from
     * one first" message, and the fourth item stays unattuned.
     */
    @Test
    void attuneFourthItemIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem first = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));
        InventoryItem second = giveItem(c.getId(), "Ring of Protection", 1, List.of("attunement"));
        InventoryItem third = giveItem(c.getId(), "Boots of Speed", 1, List.of("attunement"));
        InventoryItem fourth = giveItem(c.getId(), "Amulet of Health", 1, List.of("attunement"));
        service.attuneItem(first.getId());
        service.attuneItem(second.getId());
        service.attuneItem(third.getId());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.attuneItem(fourth.getId()));
        assertTrue(ex.getMessage().contains("Unattune from one first"));
        PlayerCharacter unchanged = service.findById(c.getId());
        assertEquals(3, attunedCount(unchanged));
        assertNull(unchanged.getItems().stream()
                .filter(i -> i.getId().equals(fourth.getId())).findFirst().orElseThrow()
                .getAttunedSlot());
    }

    /*
     * TEST: unattuneItemFreesTheSlot()
     * -------------------------------
     * Unattuning from an item clears its slot. The next attunement
     * takes that freed slot (the first free one), not a fourth: here
     * the middle item (slot 2) is freed, so the new item takes slot 2.
     */
    @Test
    void unattuneItemFreesTheSlot() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem first = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));
        InventoryItem second = giveItem(c.getId(), "Ring of Protection", 1, List.of("attunement"));
        InventoryItem third = giveItem(c.getId(), "Boots of Speed", 1, List.of("attunement"));
        InventoryItem fourth = giveItem(c.getId(), "Amulet of Health", 1, List.of("attunement"));
        service.attuneItem(first.getId());
        service.attuneItem(second.getId());
        service.attuneItem(third.getId());

        PlayerCharacter afterUnattune = service.unattuneItem(second.getId());
        assertNull(afterUnattune.getItems().stream()
                .filter(i -> i.getId().equals(second.getId())).findFirst().orElseThrow()
                .getAttunedSlot());
        assertEquals(2, attunedCount(afterUnattune));

        PlayerCharacter updated = service.attuneItem(fourth.getId());
        InventoryItem attuned = updated.getItems().stream()
                .filter(i -> i.getId().equals(fourth.getId())).findFirst().orElseThrow();
        assertEquals(2, attuned.getAttunedSlot());
        assertEquals(3, attunedCount(updated));
    }

    /*
     * TEST: unattuneItemNotAttunedIsRejected()
     * ---------------------------------------
     * Unattuning from an item that is not attuned is refused: there
     * is nothing to break.
     */
    @Test
    void unattuneItemNotAttunedIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem cloak = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));

        assertThrows(IllegalArgumentException.class,
                () -> service.unattuneItem(cloak.getId()));
    }

    /*
     * TEST: attuneAsAnotherPlayerIsRejected()
     * --------------------------------------
     * Uri may not attune on Jelly's character: the ownership check
     * refuses with a 403 (Forbidden), the same as every other
     * character change.
     */
    @Test
    void attuneAsAnotherPlayerIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        InventoryItem cloak = giveItem(c.getId(), "Cloak of Protection", 1, List.of("attunement"));
        loginAs("uri", "ROLE_PLAYER");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.attuneItem(cloak.getId()));
        assertEquals(403, ex.getStatusCode().value());
    }
}
