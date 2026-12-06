package com.tiskish.GMporium;

import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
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
 * This file proves the per-player rule actually works: a player only
 * sees and touches their OWN character, and the DM sees everything.
 * Each test follows the same three steps:
 *   1. ARRANGE: create two characters with different owners, then
 *      pretend to be a certain user (log in as the DM, or as a player).
 *   2. ACT: call the service the way the app would (list characters,
 *      open one, damage one, equip an item).
 *   3. ASSERT: check the result is what the rule says it should be.
 *
 * HOW WE "LOG IN" IN A TEST
 * -------------------------
 * There is no browser and no password check here. Instead we tell
 * Spring Security directly who the current user is, with
 * SecurityContextHolder. That is the same place CharacterService reads
 * the username and role from in the real app, so the service cannot
 * tell the difference between a test login and a real one.
 * loginAs("jelly", "ROLE_PLAYER") means "from now on, act as if the
 * player jelly is logged in". loginAs("dm", "ROLE_DM") means the DM.
 * The @AfterEach method at the bottom clears the login after every
 * test, so one test's login can never leak into the next test.
 *
 * WHY @SpringBootTest AND @Transactional
 * --------------------------------------
 * @SpringBootTest starts the real app (with the real H2 database) for
 * these tests, just like the other service tests. @Transactional rolls
 * back every change after each test, so tests never pollute each other.
 * NOTE: the app's SeedData also runs, so the four seeded characters
 * (Uri, Etsuko, Jelly, Odessa) already exist. The tests below therefore
 * check "does the list contain / not contain this character?" instead
 * of "is the list exactly this size?", so the seeded characters cannot
 * break them.
 */
@SpringBootTest
@Transactional
class CharacterVisibilityTest {

        @Autowired
        private CharacterService service;

        /*
         * HELPER: newCharacter()
         * ----------------------
         * Create a character owned by one specific login name and save it.
         * For example, newCharacter("Test Uri", "uri", 30) makes a character
         * whose ownerUsername is "uri", so only login "uri" (and the DM)
         * may see it. The DM must set ownerUsername like this when creating
         * a character in the real app too, or no player will ever see it.
         */
        private PlayerCharacter newCharacter(String name, String owner, int maxHp) {
                PlayerCharacter c = new PlayerCharacter();
                c.setName(name);
                c.setCharacterClass("Fighter");
                c.setLevel(1);
                c.setOwnerUsername(owner);
                c.setMaxHp(maxHp);
                return service.create(c);
        }

        /*
         * HELPER: loginAs()
         * -----------------
         * Pretend a user is logged in for the rest of this test.
         * - username: the login name, for example "jelly" or "dm".
         * - role: "ROLE_PLAYER" for a normal player, "ROLE_DM" for the DM.
         * Spring stores roles with the "ROLE_" prefix, so we pass the full
         * word, not just "DM" or "PLAYER".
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
         * in. Without this, a test that logs in as "jelly" could quietly
         * affect the test that runs after it, which would be very confusing.
         */
        @AfterEach
        void clearLogin() {
                SecurityContextHolder.clearContext();
        }

        /*
         * TEST 1: dmSeesWholeParty()
         * --------------------------
         * The DM should see every character, including both characters we
         * create here. If the DM's list is missing one of them, the DM view
         * is broken (and the DM could not run the game from the app).
         */
        @Test
        void dmSeesWholeParty() {
                PlayerCharacter uri = newCharacter("Test Uri", "uri", 30);
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                loginAs("dm", "ROLE_DM");

                List<PlayerCharacter> visible = service.findVisibleToCurrentUser();

                assertTrue(visible.stream().anyMatch(c -> c.getId().equals(uri.getId())),
                                "DM should see Uri's character");
                assertTrue(visible.stream().anyMatch(c -> c.getId().equals(etsuko.getId())),
                                "DM should see Etsuko's character");
        }

        /*
         * TEST 2: playerSeesOnlyOwnCharacter()
         * ------------------------------------
         * A player should see their own character and NOT the other
         * player's character. Here we log in as "uri", so the list must
         * contain the uri-owned character and must not contain the
         * etsuko-owned one. (The seeded Uri also appears, which is correct:
         * it is owned by "uri" too.)
         */
        @Test
        void playerSeesOnlyOwnCharacter() {
                PlayerCharacter uri = newCharacter("Test Uri", "uri", 30);
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                loginAs("uri", "ROLE_PLAYER");

                List<PlayerCharacter> visible = service.findVisibleToCurrentUser();

                assertTrue(visible.stream().anyMatch(c -> c.getId().equals(uri.getId())),
                                "Uri should see their own character");
                assertTrue(visible.stream().noneMatch(c -> c.getId().equals(etsuko.getId())),
                                "Uri should NOT see Etsuko's character");
                assertTrue(visible.stream().allMatch(c -> "uri".equals(c.getOwnerUsername())),
                                "Every character a player sees must be owned by that player");
        }

        /*
         * TEST 3: playerCannotOpenAnotherPlayersCharacter()
         * ------------------------------------------------
         * Filtering the list is not enough on its own: a player could still
         * guess another character's id number and ask for it directly.
         * Here Uri asks for Etsuko's character by id. That must fail with
         * a 403 (Forbidden) error, and the character must never be returned.
         * assertThrows() checks that the code throws the expected error
         * instead of returning normally.
         */
        @Test
        void playerCannotOpenAnotherPlayersCharacter() {
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                loginAs("uri", "ROLE_PLAYER");

                ResponseStatusException thrown = assertThrows(ResponseStatusException.class,
                                () -> service.findById(etsuko.getId()),
                                "Opening another player's character must be rejected");
                assertEquals(HttpStatus.FORBIDDEN, thrown.getStatusCode(),
                                "The rejection must be a 403 Forbidden, not some other error");
        }

        /*
         * TEST 4: playerCannotDamageAnotherPlayersCharacter()
         * --------------------------------------------------
         * Same idea as test 3, but for changing a character instead of just
         * reading it. Uri tries to damage Etsuko's character. That must
         * fail with a 403, and Etsuko's HP must stay exactly where it was.
         * The second half matters: throwing the error is not enough if the
         * damage was already applied before the check ran.
         */
        @Test
        void playerCannotDamageAnotherPlayersCharacter() {
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                loginAs("uri", "ROLE_PLAYER");

                assertThrows(ResponseStatusException.class,
                                () -> service.applyDamage(etsuko.getId(), 10),
                                "Damaging another player's character must be rejected");

                // Log out (no login = test mode, no access check) and re-read
                // the character to prove its HP never changed.
                SecurityContextHolder.clearContext();
                assertEquals(30, service.findById(etsuko.getId()).getCurrentHp(),
                                "Etsuko's HP must be unchanged after the rejected damage");
        }

        /*
         * TEST 5: dmCanOpenAnyCharacter()
         * -------------------------------
         * The other side of the rule: the DM must NOT be blocked by the
         * ownership check. The DM opens Etsuko's character by id and gets
         * it back normally, with no error thrown.
         */
        @Test
        void dmCanOpenAnyCharacter() {
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                loginAs("dm", "ROLE_DM");

                PlayerCharacter found = service.findById(etsuko.getId());

                assertEquals("Test Etsuko", found.getName(), "DM should be able to open any character");
        }

        /*
         * TEST 6: playerCannotEquipAnotherPlayersItem()
         * --------------------------------------------
         * Items are checked through their character, not on their own.
         * Here Etsuko owns a sword. Uri tries to equip it. That must fail
         * with a 403, because the sword belongs to Etsuko's character.
         * This test is what proves the ItemController endpoints are safe
         * too, since they all run through this same service method.
         */
        @Test
        void playerCannotEquipAnotherPlayersItem() {
                PlayerCharacter etsuko = newCharacter("Test Etsuko", "etsuko", 30);
                InventoryItem sword = service.addItem(etsuko.getId(), "Longsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 3, Rarity.COMMON, null, null, null,
                                List.of());
                loginAs("uri", "ROLE_PLAYER");

                ResponseStatusException thrown = assertThrows(ResponseStatusException.class,
                                () -> service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND),
                                "Equipping another player's item must be rejected");
                assertEquals(HttpStatus.FORBIDDEN, thrown.getStatusCode(),
                                "The rejection must be a 403 Forbidden, not some other error");
        }

        /*
         * TEST 7: noLoginBehavesLikeBefore()
         * ----------------------------------
         * When nobody is logged in at all, the service allows the call.
         * That only happens in automated tests, which call the service
         * directly without a web request. Real web requests always have a
         * login, because SecurityConfig requires one for every /api/ address.
         * This test locks in that behaviour, so the older tests (which never
         * log in) keep passing exactly as they did before this change.
         */
        @Test
        void noLoginBehavesLikeBefore() {
                PlayerCharacter c = newCharacter("Test", "uri", 30);

                // No loginAs() call here on purpose: nobody is logged in.
                PlayerCharacter found = service.findById(c.getId());

                assertEquals("Test", found.getName(), "With no login, the service should still work (test mode)");
        }
}
