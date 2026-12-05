package com.tiskish.GMporium.repository;

import com.tiskish.GMporium.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * The database tool for logins. It is an interface, not a class: Spring
 * Data JPA reads it and writes the implementation for you, so there is
 * no SQL to write here.
 *
 * JpaRepository<AppUser, Long> already gives you the basics for free:
 * save a user, find one by id, list all users, delete one, count them.
 * The one method written here by hand is findByUsername: Spring Data
 * builds the query from the method's name ("find by username"), and
 * returns an Optional because the username might not exist. That is the
 * method JpaUserDetailsService calls on every login.
 */
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);
}
