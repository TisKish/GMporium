package com.tiskish.GMporium.service;

import com.tiskish.GMporium.model.AppUser;
import com.tiskish.GMporium.repository.AppUserRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is the part Spring Security calls on every login. Its one job is
 * loadUserByUsername: given a login name, find that person's row in the
 * app_users table and hand Spring a UserDetails object built from it
 * (username, password hash, and role). Spring then checks the password
 * the person typed against the stored hash itself; this class never sees
 * the typed password and never compares passwords by hand.
 *
 * WHY THIS EXISTS
 * ---------------
 * The old code kept the logins hardcoded in SecurityConfig.java, in an
 * InMemoryUserDetailsManager. That meant changing a password meant
 * editing code. Now the logins live in the database, so this class reads
 * them from there instead. Spring Boot notices this @Service bean and
 * uses it automatically: together with the PasswordEncoder bean in
 * SecurityConfig, it is all the login system needs. There is no
 * users() bean in SecurityConfig anymore.
 *
 * THE ROLE NAME
 * -------------
 * .roles("DM") tells Spring the user has authority "ROLE_DM". That is
 * the name @PreAuthorize("hasRole('DM')") checks elsewhere in the app,
 * so the DM role in the database maps to the DM checks in the code.
 * A disabled user (enabled = false) is handed to Spring with
 * .disabled(true), so their password is correct and they still cannot
 * log in.
 */
@Service
public class JpaUserDetailsService implements UserDetailsService {

    private final AppUserRepository users;

    // Spring hands us the user repository when this service is created.
    public JpaUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Look the login name up in the database. If there is no row
        // with that name, there is no such login: throw, and Spring
        // answers the login attempt with 401.
        AppUser user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user: " + username));

        // Build Spring's UserDetails from the row: the stored hash (never
        // a plain password), the role from the database, and the enabled
        // switch. Spring does the password check from here.
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .disabled(!user.isEnabled())
                .build();
    }
}
