package com.tiskish.GMporium;

import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.model.Recipe;
import com.tiskish.GMporium.model.RecipeIngredient;
import com.tiskish.GMporium.repository.CatalogItemRepository;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
 * This file proves crafting works, using the real database (H2, in
 * memory) instead of fakes. Each test follows the same three steps:
 *   1. ARRANGE: make a test character owned by "jelly", give them
 *      the tool and ingredients, and make a recipe.
 *   2. ACT: list the visible recipes, or craft the recipe.
 *   3. ASSERT: check the result is what the rule says it should be.
 * @Transactional on the class rolls back every change after each test,
 * so tests never pollute each other. SeedData runs too, so the catalog
 * already holds the standard items when these tests start: "Herbalism
 * Kit", "Mandrake Root", "Potion of Healing", and "Antitoxin" are all
 * seeded, so the recipes below use real catalog names.
 * The helpers below keep the tests short: newCharacter() makes a test
 * character, loginAs() pretends a user is logged in, findCatalog()
 * looks a seeded catalog entry up by name, giveItem() puts an item
 * in the character's backpack, and makePotionRecipe() builds the
 * "Brew Potion of Healing" recipe (Herbalism Kit, 2 x Mandrake Root,
 * free) and the "Brew Antitoxin" recipe (Herbalism Kit, 1 x Mandrake
 * Root, 25 gp).
 */
@SpringBootTest
@Transactional
class CraftingTest {

    @Autowired
    private CharacterService service;

    @Autowired
    private CatalogItemRepository catalog;

    /*
     * HELPER: newCharacter()
     * ----------------------
     * Make a test character owned by "jelly", and save it. The owner
     * matters here: the "another player cannot craft" test logs in as
     * "uri" and tries to craft on Jelly's character, which must be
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
     * HELPER: findCatalog()
     * ---------------------
     * Look a seeded catalog entry up by its exact name. The catalog is
     * seeded by SeedData, so "Potion of Healing" is always there. If the
     * name is wrong, the test fails here with a clear message instead
     * of a confusing null further down.
     */
    private CatalogItem findCatalog(String name) {
        return catalog.findByNameContainingIgnoreCaseOrderByNameAsc(
                name, PageRequest.of(0, 20))
                .stream().filter(e -> e.getName().equals(name)).findFirst().orElseThrow();
    }

    /*
     * HELPER: giveItem()
     * ------------------
     * Put an item in the character's backpack, by name and count.
     * The category and weight do not matter for crafting (matching
     * is by name only), so they are fixed to INGREDIENT and 0.
     * Returns the created stack, so tests can remove it again.
     */
    private InventoryItem giveItem(Long characterId, String name, int quantity) {
        return service.addItem(characterId, name, quantity, null,
                ItemCategory.INGREDIENT, ItemSubcategory.NONE, 0, Rarity.COMMON,
                null, null, null, null, null, List.of());
    }

    /*
     * HELPER: countOf()
     * -----------------
     * How many of the named item the character owns, added up across
     * every stack with that name. Zero when there is no such stack.
     */
    private int countOf(PlayerCharacter c, String name) {
        return c.getItems().stream()
                .filter(i -> name.equals(i.getName()))
                .mapToInt(InventoryItem::getQuantity)
                .sum();
    }

    /*
     * HELPER: makePotionRecipe()
     * -------------------------
     * Build the "Brew Potion of Healing" recipe: it needs a Herbalism
     * Kit, consumes 2 x Mandrake Root, costs nothing, and yields
     * 1 Potion of Healing. The recipe is saved and returned.
     */
    private Recipe makePotionRecipe() {
        return service.createRecipe("Brew Potion of Healing", "Herbalism Kit",
                findCatalog("Potion of Healing").getId(), 1, null,
                List.of(new RecipeIngredient("Mandrake Root", 2)));
    }

    /*
     * HELPER: makeAntitoxinRecipe()
     * ----------------------------
     * Build the "Brew Antitoxin" recipe: it needs a Herbalism Kit,
     * consumes 1 x Mandrake Root, costs 25 gold, and yields
     * 1 Antitoxin. The recipe is saved and returned.
     */
    private Recipe makeAntitoxinRecipe() {
        return service.createRecipe("Brew Antitoxin", "Herbalism Kit",
                findCatalog("Antitoxin").getId(), 1, 25,
                List.of(new RecipeIngredient("Mandrake Root", 1)));
    }

    /*
     * TEST: recipeHiddenWithoutTool()
     * ------------------------------
     * A recipe whose tool the character does not own must not appear
     * in their list at all. The book is shared, but visibility is
     * per character: no Herbalism Kit, no potion recipe.
     */
    @Test
    void recipeHiddenWithoutTool() {
        PlayerCharacter c = newCharacter("Test");
        makePotionRecipe();
        assertTrue(service.listRecipesForCharacter(c.getId()).isEmpty());
    }

    /*
     * TEST: recipeVisibleWithTool()
     * ----------------------------
     * The same recipe appears as soon as the character owns the tool.
     * Owning it is the whole rule: it does not need to be equipped.
     */
    @Test
    void recipeVisibleWithTool() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        List<Recipe> visible = service.listRecipesForCharacter(c.getId());
        assertEquals(1, visible.size());
        assertEquals(recipe.getId(), visible.get(0).getId());
    }

    /*
     * TEST: craftConsumesIngredientsAndYieldsOutput()
     * ---------------------------------------------
     * Brewing one potion with 2 Mandrake Root in the pack leaves no
     * roots behind (the stack hits zero and is removed) and adds
     * 1 Potion of Healing.
     */
    @Test
    void craftConsumesIngredientsAndYieldsOutput() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 2);

        PlayerCharacter updated = service.craftRecipe(c.getId(), recipe.getId(), 1);
        assertEquals(0, countOf(updated, "Mandrake Root"));
        assertEquals(1, countOf(updated, "Potion of Healing"));
    }

    /*
     * TEST: craftMultipleAtOnce()
     * --------------------------
     * Crafting 2 potions at once consumes 4 roots (2 per craft) and
     * yields 2 potions. The quantity multiplies everything: each
     * ingredient count and the output count.
     */
    @Test
    void craftMultipleAtOnce() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 4);

        PlayerCharacter updated = service.craftRecipe(c.getId(), recipe.getId(), 2);
        assertEquals(0, countOf(updated, "Mandrake Root"));
        assertEquals(2, countOf(updated, "Potion of Healing"));
    }

    /*
     * TEST: craftWithoutEnoughIngredientsIsRejectedAndConsumesNothing()
     * ----------------------------------------------------------------
     * Brewing with only 1 root when the recipe needs 2 must fail, and
     * the failure must consume nothing: the 1 root is still there and
     * no potion appears. The check happens before anything is taken.
     */
    @Test
    void craftWithoutEnoughIngredientsIsRejectedAndConsumesNothing() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 1);

        assertThrows(IllegalArgumentException.class,
                () -> service.craftRecipe(c.getId(), recipe.getId(), 1));
        PlayerCharacter unchanged = service.findById(c.getId());
        assertEquals(1, countOf(unchanged, "Mandrake Root"));
        assertEquals(0, countOf(unchanged, "Potion of Healing"));
    }

    /*
     * TEST: craftWithoutToolIsRejected()
     * ---------------------------------
     * A recipe that was visible while the character owned the tool
     * must refuse to craft once the tool is gone. The craft checks
     * the tool again at craft time, it does not trust the list.
     */
    @Test
    void craftWithoutToolIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        InventoryItem kit = giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 2);
        service.removeItem(kit.getId());

        assertThrows(IllegalArgumentException.class,
                () -> service.craftRecipe(c.getId(), recipe.getId(), 1));
    }

    /*
     * TEST: craftWithoutEnoughGoldIsRejectedAndConsumesNothing()
     * ---------------------------------------------------------
     * Brewing an antitoxin costs 25 gold. With only 10 gold the craft
     * must fail, and the failure must consume nothing: the root is
     * still there, the gold is still 10, and no antitoxin appears.
     */
    @Test
    void craftWithoutEnoughGoldIsRejectedAndConsumesNothing() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makeAntitoxinRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 1);
        service.setGold(c.getId(), 10);

        assertThrows(IllegalArgumentException.class,
                () -> service.craftRecipe(c.getId(), recipe.getId(), 1));
        PlayerCharacter unchanged = service.findById(c.getId());
        assertEquals(1, countOf(unchanged, "Mandrake Root"));
        assertEquals(10, unchanged.getGold());
        assertEquals(0, countOf(unchanged, "Antitoxin"));
    }

    /*
     * TEST: craftDeductsGold()
     * -----------------------
     * Brewing one antitoxin with 100 gold leaves 75 gold behind:
     * the 25 gp cost is paid once per craft.
     */
    @Test
    void craftDeductsGold() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makeAntitoxinRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 1);
        service.setGold(c.getId(), 100);

        PlayerCharacter updated = service.craftRecipe(c.getId(), recipe.getId(), 1);
        assertEquals(75, updated.getGold());
        assertEquals(1, countOf(updated, "Antitoxin"));
    }

    /*
     * TEST: freeRecipeCostsNoGold()
     * ----------------------------
     * A recipe with no gold cost (null) leaves the gold untouched:
     * brewing a free potion with 40 gold still leaves 40 gold.
     */
    @Test
    void freeRecipeCostsNoGold() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 2);
        service.setGold(c.getId(), 40);

        PlayerCharacter updated = service.craftRecipe(c.getId(), recipe.getId(), 1);
        assertEquals(40, updated.getGold());
    }

    /*
     * TEST: craftAsAnotherPlayerIsRejected()
     * ------------------------------------
     * Uri may not craft on Jelly's character: the ownership check
     * refuses with a 403 (Forbidden), the same as every other
     * character change.
     */
    @Test
    void craftAsAnotherPlayerIsRejected() {
        PlayerCharacter c = newCharacter("Test");
        Recipe recipe = makePotionRecipe();
        giveItem(c.getId(), "Herbalism Kit", 1);
        giveItem(c.getId(), "Mandrake Root", 2);
        loginAs("uri", "ROLE_PLAYER");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.craftRecipe(c.getId(), recipe.getId(), 1));
        assertEquals(403, ex.getStatusCode().value());
    }

    /*
     * TEST: createRecipeRejectsDuplicateName()
     * ---------------------------------------
     * Two recipes cannot share a name: the second "Brew Healing
     * Potion" is rejected, so the book never holds two recipes with
     * the same name.
     */
    @Test
    void createRecipeRejectsDuplicateName() {
        makePotionRecipe();
        assertThrows(IllegalArgumentException.class, () -> service.createRecipe(
                "Brew Potion of Healing", "Herbalism Kit",
                findCatalog("Potion of Healing").getId(), 1, null,
                List.of(new RecipeIngredient("Mandrake Root", 2))));
    }

    /*
     * TEST: setGoldRejectsNegative()
     * -----------------------------
     * Gold cannot go below zero: setting it to -5 is rejected.
     */
    @Test
    void setGoldRejectsNegative() {
        PlayerCharacter c = newCharacter("Test");
        assertThrows(IllegalArgumentException.class, () -> service.setGold(c.getId(), -5));
    }

    /*
     * TEST: setGoldSetsTheBalance()
     * ----------------------------
     * Setting gold to 120 stores 120: loot and shopping land here.
     */
    @Test
    void setGoldSetsTheBalance() {
        PlayerCharacter c = newCharacter("Test");
        PlayerCharacter updated = service.setGold(c.getId(), 120);
        assertEquals(120, updated.getGold());
    }
}
