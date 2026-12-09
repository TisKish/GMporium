package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Recipe;
import com.tiskish.GMporium.model.RecipeIngredient;
import com.tiskish.GMporium.service.CharacterService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is a "controller". Think of it as the front desk of the backend
 * for crafting: it receives a web request ("show me the recipes I can
 * use", "brew 3 Potion of Healings", "add a new recipe"), passes it to
 * CharacterService (the brains, in service/CharacterService.java),
 * and sends the answer back.
 *
 * This file is THIN on purpose: it contains no game rules and no
 * database code. All of that lives in the service. That split is what
 * makes the service easy to test without starting a web server.
 *
 * WHERE THE RULES LIVE
 * --------------------
 * The rule "a player only sees recipes for tools they own" is
 * enforced in CharacterService, not here: the list endpoint below
 * asks the service for that character's visible recipes, and the
 * craft endpoint re-checks the tool, ingredients, and gold before
 * taking anything. The one rule that DOES live here is the DM-only
 * rule on adding recipes: @PreAuthorize("hasRole('DM')") on
 * createRecipe() below, so only the DM can write to the book.
 * Players may only read it and craft from it.
 */
@RestController
@RequestMapping("/api")
public class RecipeController {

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
    public RecipeController(CharacterService service) {
        this.service = service;
    }

    /*
     * listRecipes() — GET /api/characters/{id}/recipes
     * ------------------------------------------------
     * The recipes this character may see: only the ones whose tool
     * is in their inventory right now. The service does the
     * filtering, so a recipe for a tool the player does not own never
     * leaves the backend. Ownership is checked in the service too:
     * a player asking for another character's recipes gets a 403.
     * Returns the visible recipes, sorted by tool, then by name.
     */
    @GetMapping("/characters/{id}/recipes")
    public List<Recipe> listRecipes(@PathVariable("id") Long id) {
        return service.listRecipesForCharacter(id);
    }

    /*
     * craftRecipe() — POST /api/characters/{id}/recipes/{recipeId}/craft
     * ------------------------------------------------------------------
     * Run a recipe a number of times (the body holds the count, for
     * example {"quantity": 3} to brew 3 potions at once). The service
     * checks the tool, every ingredient, and the gold for the whole
     * batch before it takes anything, so a failed craft leaves the
     * inventory untouched. On success it consumes the ingredients
     * and gold, adds the finished items, and returns the updated
     * character. Same ownership check as every other character
     * change, inside the service.
     */
    @PostMapping("/characters/{id}/recipes/{recipeId}/craft")
    public PlayerCharacter craftRecipe(@PathVariable("id") Long id,
            @PathVariable("recipeId") Long recipeId,
            @Valid @RequestBody Requests.CraftRecipeRequest body) {
        return service.craftRecipe(id, recipeId, body.quantity());
    }

    /*
     * createRecipe() — POST /api/recipes (DM ONLY)
     * -------------------------------------------
     * Add a recipe to the shared recipe book. This is the early
     * version of putting recipes in: the DM fills in the form on the
     * crafting screen, and the recipe is there for every player who
     * owns the tool. @PreAuthorize("hasRole('DM')") means Spring
     * checks the role before this method runs: a player calling this
     * address gets a 403. The body holds the name, tool, output
     * catalog item, output count, optional gold cost, and the
     * ingredient list (see Requests.CreateRecipeRequest). Returns the
     * saved recipe, with HTTP 201 (Created).
     */
    @PostMapping("/recipes")
    @PreAuthorize("hasRole('DM')")
    @ResponseStatus(HttpStatus.CREATED)
    public Recipe createRecipe(@Valid @RequestBody Requests.CreateRecipeRequest body) {
        // The service takes RecipeIngredient objects, not the request
        // records, so we convert each ingredient row here: a name and
        // a count become one RecipeIngredient. The service then links
        // each one to the new recipe before saving.
        List<RecipeIngredient> ingredients = body.ingredients().stream()
                .map(r -> new RecipeIngredient(r.name(), r.quantity()))
                .toList();
        return service.createRecipe(body.name(), body.toolName(),
                body.outputCatalogItemId(), body.outputQuantity(),
                body.goldCost(), ingredients);
    }
}
