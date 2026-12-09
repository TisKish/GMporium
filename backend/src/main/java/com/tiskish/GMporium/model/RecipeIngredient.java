package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * One ingredient of one recipe: "2 x Mandrake Root" on the "Brew
 * Potion of Healing" recipe. A recipe holds a list of these; each one is
 * an item name plus a count for ONE craft. (A craft of 3 potions
 * consumes 3 times each count: the multiplying happens in the service,
 * not here.)
 *
 * WHY A NAME, NOT A LINK?
 * -----------------------
 * The ingredient names an item by its exact name, not by a link to a
 * catalog row. That is deliberate: the character's inventory stacks
 * carry names, not catalog ids, so the craft check adds up stacks by
 * name ("how many Mandrake Root do I have?"). The name must match an
 * inventory item's name exactly, including capital letters.
 *
 * THE FIELDS
 * ----------
 * - id: the database's own number for this row.
 * - recipe: the recipe this ingredient belongs to. @JsonBackReference
 *   stops Jackson from serializing the recipe again inside each
 *   ingredient (which would loop forever): the recipe holds the list,
 *   the ingredient points back, and only the recipe side is sent.
 * - itemName: the ingredient's name, for example "Mandrake Root".
 * - quantity: how many of that item ONE craft consumes.
 */
@Entity
@Table(name = "recipe_ingredients")
public class RecipeIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipe_id", nullable = false)
    @JsonBackReference
    private Recipe recipe;

    @Column(name = "item_name", nullable = false)
    private String itemName;

    @Column(nullable = false)
    private int quantity;

    // JPA needs a no-argument constructor. It is protected so only JPA
    // uses it; the rest of the code uses the setters.
    protected RecipeIngredient() {
    }

    // The constructor the service and SeedData use: the ingredient's
    // name and count for one craft. The recipe is attached after, with
    // setRecipe(), because the recipe is still being built when its
    // ingredients are made.
    public RecipeIngredient(String itemName, int quantity) {
        this.itemName = itemName;
        this.quantity = quantity;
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

    public Recipe getRecipe() {
        return recipe;
    }

    public void setRecipe(Recipe recipe) {
        this.recipe = recipe;
    }

    public String getItemName() {
        return itemName;
    }

    public void setItemName(String itemName) {
        this.itemName = itemName;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
