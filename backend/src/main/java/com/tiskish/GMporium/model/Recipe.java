package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * One crafting recipe in the shared recipe book: "Brew Healing
 * Potion" needs a tool, some ingredients, and sometimes gold, and
 * yields a catalog item. The book is SHARED by the whole table: every
 * player sees the same recipes, but only the ones whose tool they own
 * (see CharacterService.listRecipesForCharacter()). A recipe never
 * belongs to one character, and it is never "learned": owning the
 * tool is the whole visibility rule.
 *
 * THE FIELDS
 * ----------
 * - id: the database's own number for this row.
 * - name: what the recipe is called, for example "Brew Healing
 *   Potion". Unique, so two recipes cannot share a name.
 * - toolName: the artisan tool the crafter must own, by exact item
 *   name, for example "Herbalism Kit". The tool is never consumed:
 *   owning it is the key that makes the recipe visible. The name must
 *   match an inventory item's name exactly, including capital
 *   letters, because ingredient and tool matching is by name.
 * - output: the catalog item one craft yields, for example the
 *   Healing Potion entry. A link to the catalog (not a copy of the
 *   fields), so a crafted potion arrives with its category, tags,
 *   price, and everything else already attached. The output must
 *   already exist in the catalog: a recipe cannot yield an item the
 *   catalog has never heard of.
 * - outputQuantity: how many of that item ONE craft makes (usually 1).
 * - goldCost: gold pieces ONE craft costs, or null for "free". Some
 *   recipes are free to make; the rest charge per craft.
 * - ingredients: the list of what one craft consumes, each an
 *   item name plus a count (see RecipeIngredient). EAGER, so the API
 *   can send the whole recipe in one go, and cascade ALL with
 *   orphanRemoval, so deleting a recipe deletes its ingredient rows
 *   and removing one from the list deletes that row too.
 */
@Entity
@Table(name = "recipes")
public class Recipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(name = "tool_name", nullable = false)
    private String toolName;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "output_catalog_item_id", nullable = false)
    private CatalogItem output;

    @Column(name = "output_quantity", nullable = false)
    private int outputQuantity = 1;

    @Column(name = "gold_cost")
    private Integer goldCost;

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JsonManagedReference
    private List<RecipeIngredient> ingredients = new ArrayList<>();

    // JPA needs a no-argument constructor. It is protected so only JPA
    // uses it; the rest of the code uses the setters.
    protected Recipe() {
    }

    /*
     * GETTERS AND SETTERS
     * -------------------
     * One pair per field. There is no setter for id: the database
     * assigns it.
     */
    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public CatalogItem getOutput() {
        return output;
    }

    public void setOutput(CatalogItem output) {
        this.output = output;
    }

    public int getOutputQuantity() {
        return outputQuantity;
    }

    public void setOutputQuantity(int outputQuantity) {
        this.outputQuantity = outputQuantity;
    }

    public Integer getGoldCost() {
        return goldCost;
    }

    public void setGoldCost(Integer goldCost) {
        this.goldCost = goldCost;
    }

    public List<RecipeIngredient> getIngredients() {
        return ingredients;
    }

    public void setIngredients(List<RecipeIngredient> ingredients) {
        this.ingredients = ingredients;
    }
}
