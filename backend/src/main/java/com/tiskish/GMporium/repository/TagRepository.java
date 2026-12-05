package com.tiskish.GMporium.repository;

import com.tiskish.GMporium.model.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * The database tool for tags. It is an interface, not a class: Spring
 * Data JPA reads it and writes the implementation for you, so there is
 * no SQL to write here.
 *
 * JpaRepository<Tag, Long> already gives you the basics for free: save
 * a tag, find one by id, list all tags, count them. The one method
 * written here by hand is findByName: Spring Data builds the query
 * from the method's name ("find by name"), and returns an Optional
 * because the tag might not exist yet. That is the method
 * CharacterService calls when it adds an item: if the tag already
 * exists, reuse that row; if not, create it. That is what stops the
 * database filling up with duplicate "healing" tags.
 */
public interface TagRepository extends JpaRepository<Tag, Long> {

    Optional<Tag> findByName(String name);
}
