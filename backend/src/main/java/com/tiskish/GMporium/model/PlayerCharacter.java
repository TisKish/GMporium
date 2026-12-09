package com.tiskish.GMporium.model;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.List;

/**
 * One player character. Named PlayerCharacter (not Character) because
 * java.lang.Character already exists and would make imports miserable.
 */
@Entity
@Table(name = "characters")
public class PlayerCharacter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    private String name;

    private String race;

    // "class" is a reserved word in Java, so the field is characterClass.
    private String characterClass;

    @Min(1)
    private int level;

    /**
     * Login name of the owning player. Square-one simplicity: a plain string.
     * A production app would use a foreign key to a users table instead.
     */
    private String ownerUsername;

    private int maxHp;
    private int currentHp;

    /*
     * GOLD: GOLD PIECES THE CHARACTER CARRIES
     * --------------------------------------
     * Whole gold pieces only (no silver or copper tracking). New
     * characters start at 0. A craft with a gold cost deducts from
     * here, and the app refuses a craft the character cannot afford.
     * The DM or the player sets it from the crafting screen (see
     * CharacterService.setGold()): loot and shopping both land here.
     */
    private int gold = 0;

    /*
     * ACTIVE WEAPON SET: 1 OR 2
     * -------------------------
     * Which of the character's two weapon sets the paper doll is
     * currently showing. Only the two hand slots (MAIN_HAND and
     * OFF_HAND) have sets; armor and rings are shared, so they are
     * the same whichever set is active. Switching sets never moves
     * an item: it only flips this number, and the doll then shows the
     * other set's weapons. New characters start on Set I. The
     * equippedSet field on each weapon says which set that weapon
     * belongs to, so the doll can tell them apart.
     */
    private int activeWeaponSet = 1;

    /**
     * Optimistic locking. If two requests load the same character and both
     * try to save HP changes, the second one fails with an
     * OptimisticLockException instead of silently overwriting the first.
     * The API translates that into a 409 ("refresh and retry").
     */
    @Version
    private Long version;

    @Embedded
    private AbilityScores abilityScores = new AbilityScores();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<TrackedResource> resources = new ArrayList<>();

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<InventoryItem> items = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRace() {
        return race;
    }

    public void setRace(String race) {
        this.race = race;
    }

    public String getCharacterClass() {
        return characterClass;
    }

    public void setCharacterClass(String characterClass) {
        this.characterClass = characterClass;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public void setMaxHp(int maxHp) {
        this.maxHp = maxHp;
    }

    public int getCurrentHp() {
        return currentHp;
    }

    public void setCurrentHp(int currentHp) {
        this.currentHp = currentHp;
    }

    public int getGold() {
        return gold;
    }

    public void setGold(int gold) {
        this.gold = gold;
    }

    public int getActiveWeaponSet() {
        return activeWeaponSet;
    }

    public void setActiveWeaponSet(int activeWeaponSet) {
        this.activeWeaponSet = activeWeaponSet;
    }

    public Long getVersion() {
        return version;
    }

    public AbilityScores getAbilityScores() {
        return abilityScores;
    }

    public void setAbilityScores(AbilityScores abilityScores) {
        this.abilityScores = abilityScores;
    }

    public List<TrackedResource> getResources() {
        return resources;
    }

    public List<InventoryItem> getItems() {
        return items;
    }

    /**
     * Derived, not stored: carrying capacity is STR x 15 lb (PHB rule).
     * A getter-only property — JPA ignores it (field access, since @Id is
     * on a field) and Jackson serializes it, so the frontend gets it free.
     */
    public int getCarryingCapacity() {
        return abilityScores.getStrength() * 15;
    }

    /** Derived, not stored: sum of weight x quantity over everything carried. */
    public double getTotalWeight() {
        return items.stream().mapToDouble(i -> i.getWeight() * i.getQuantity()).sum();
    }
}
