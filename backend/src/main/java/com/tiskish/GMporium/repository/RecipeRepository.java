package com.tiskish.GMporium.repository;

import com.tiskish.GMporium.model.Recipe;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the database helper for recipes: it is the object the
 * service talks to when it needs a recipe row. It is an interface, not
 * a class: Spring Data JPA writes the implementation at startup, so
 * there is no SQL in here at all. The two methods below are the only
 * ones the service needs:
 *   - findAll(): every recipe in the book (the service then filters
 *     by the tools the character owns).
 *   - findByName(name): one recipe by its exact name, for the
 *     duplicate-name check when the DM adds a recipe.
 */
public interface RecipeRepository extends JpaRepository<Recipe, Long> {
    Optional<Recipe> findByName(String name);
}
