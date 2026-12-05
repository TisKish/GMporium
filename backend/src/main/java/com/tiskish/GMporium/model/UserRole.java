package com.tiskish.GMporium.model;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * The two roles a login can have. A DM sees the whole party and can
 * touch any character. A PLAYER sees only the character whose
 * ownerUsername matches their own login name. Stored in the database
 * as plain text ("DM" or "PLAYER"), because AppUser stores its role
 * with @Enumerated(EnumType.STRING).
 */
public enum UserRole {
    DM,
    PLAYER
}
