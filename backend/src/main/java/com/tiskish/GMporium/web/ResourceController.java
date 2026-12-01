package com.tiskish.GMporium.web;

import com.tiskish.GMporium.model.TrackedResource;
import com.tiskish.GMporium.service.CharacterService;
import org.springframework.web.bind.annotation.*;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This is a "controller" for tracked resources: the limited-use things
 * on a sheet, like spell slots, ki points, Wild Shape, or Action Surge.
 * It has only two actions: spend one use, or refill one back to full.
 * Like the other controllers, it is THIN on purpose: it only takes the
 * web request and hands it to CharacterService (the brains), then sends
 * the answer back. It holds no game rules of its own.
 *
 * WHERE THE PER-PLAYER RULES LIVE
 * -------------------------------
 * The rule "a player may only spend or refill their OWN resources" is
 * enforced in CharacterService, not here. Each service method below
 * (useResource, restoreResource) loads the resource, finds the
 * character that resource belongs to, and calls requireAccess() on that
 * character BEFORE changing anything. So a player who guesses another
 * player's resource id number still gets a 403 (Forbidden) instead of
 * spending that player's spell slots. The DM may touch any resource.
 * That is why you will not see any ownership code in this file: it is
 * already handled one layer down, in exactly one place, so it cannot
 * be forgotten on one endpoint and remembered on another.
 * (Item actions live in ItemController, not here, for the same reason:
 * one file per kind of thing, each one thin.)
 */
@RestController
public class ResourceController {

    /*
     * THE SERVICE WE DELEGATE TO
     * ---------------------------
     * Spring hands us one CharacterService when this controller is
     * created. Both methods below call it, and the service is where
     * the ownership check happens. We never talk to the database here.
     */
    private final CharacterService service;

    /*
     * THE CONSTRUCTOR
     * ---------------
     * Spring calls this once at startup and passes in the service.
     * We store it in the field above so the methods below can use it.
     */
    public ResourceController(CharacterService service) {
        this.service = service;
    }

    /*
     * use() — POST /api/resources/{id}/use
     * ------------------------------------
     * Spend one use of a resource. For example, using one Wild Shape
     * drops its current number from 2 to 1. It never drops below 0.
     * Ownership: the service checks that the resource belongs to the
     * caller (or the caller is the DM) before spending it. A player
     * cannot spend someone else's spell slots. Returns the updated
     * resource (just the resource, not the whole character).
     */
    @PostMapping("/api/resources/{id}/use")
    public TrackedResource use(@PathVariable("id") Long id) {
        return service.useResource(id);
    }

    /*
     * restore() — POST /api/resources/{id}/restore
     * --------------------------------------------
     * Refill one resource back to its maximum. For example, restoring
     * a 2-use resource sets its current number back to 2.
     * Ownership: the service checks that the resource belongs to the
     * caller (or the caller is the DM) before refilling it. Returns the
     * updated resource (just the resource, not the whole character).
     */
    @PostMapping("/api/resources/{id}/restore")
    public TrackedResource restore(@PathVariable("id") Long id) {
        return service.restoreResource(id);
    }
}
