package com.tiskish.GMporium.model;

import jakarta.persistence.*;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * One login: one row in the app_users table. This replaces the old
 * hardcoded users that lived in SecurityConfig.java: instead of logins
 * baked into the source code, they now live in the database, so they
 * survive restarts and can be changed without editing code and
 * rebuilding.
 *
 * THE FIELDS, ONE BY ONE
 * ----------------------
 * - id: the database's own number for this row. @Id marks it as the
 *   primary key, and @GeneratedValue means Postgres assigns it.
 * - username: the login name (for example "jelly"). Unique: two logins
 *   can never share a name, or nobody could tell them apart.
 * - passwordHash: the BCrypt hash of the password, never the password
 *   itself. When someone logs in, Spring hashes what they typed and
 *   compares the hashes. The plain password is never stored anywhere.
 * - role: DM or PLAYER (see UserRole.java). Stored as text.
 * - enabled: a switch. True means the login works. Set it to false to
 *   lock someone out without deleting their row.
 *
 * This class holds no login logic itself: JpaUserDetailsService is the
 * part that reads these rows when someone logs in, and SeedData is the
 * part that creates the first five rows on a fresh database.
 */
@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled = true;

    // JPA needs a no-argument constructor. It is protected so only JPA
    // and this package use it; the rest of the code uses the one below.
    protected AppUser() {
    }

    // The constructor the rest of the code uses: give it a username, an
    // already-hashed password (hash it with PasswordEncoder first, never
    // pass a plain password in here), and a role. Enabled starts true.
    public AppUser(String username, String passwordHash, UserRole role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /*
     * GETTERS AND SETTERS
     * -------------------
     * One pair per field: a getter reads it, a setter changes it.
     * There is no setter for id: the database assigns it. setEnabled
     * is the lockout switch: setEnabled(false) disables the login.
     */
    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
