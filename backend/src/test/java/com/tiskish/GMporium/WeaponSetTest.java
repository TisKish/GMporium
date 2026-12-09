package com.tiskish.GMporium;

import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/*
 * WHAT THIS FILE TESTS, IN PLAIN ENGLISH
 * ---------------------------------------
 * This file proves the Diablo-style weapon sets work, using the real
 * database (H2, in memory) instead of fakes. The idea: every character
 * has TWO weapon sets, Set I and Set II, each holding one main-hand
 * weapon and one off-hand weapon (or shield). Only the two hand slots
 * have sets. Armor, rings, and everything else is shared: a helmet is
 * the same helmet whichever set is active.
 *
 * Switching sets never moves an item. It only flips the character's
 * activeWeaponSet number, and the paper doll then shows the other
 * set's weapons. Both sets stay equipped the whole time, which is
 * the entire point: you flip back and forth with one tap.
 *
 * Each test follows the same three steps as InventoryServiceTest:
 *   1. ARRANGE: make a test character and give it an item.
 *   2. ACT: call the service the way the app would (equip, switch).
 *   3. ASSERT: check the result is what the rule says it should be.
 * @Transactional on the class rolls back every change after each test,
 * so tests never pollute each other.
 */
@SpringBootTest
@Transactional
class WeaponSetTest {

        @Autowired
        private CharacterService service;

        /*
         * HELPER: newCharacter()
         * ----------------------
         * Make a test character with a given name and strength, and save
         * it. Level is 1 and max HP is 30 for every test character: the
         * exact numbers do not matter, they just need to be valid.
         */
        private PlayerCharacter newCharacter(String name, int strength) {
                PlayerCharacter c = new PlayerCharacter();
                c.setName(name);
                c.setCharacterClass("Fighter");
                c.setLevel(1);
                c.setMaxHp(30);
                c.getAbilityScores().setStrength(strength);
                return service.create(c);
        }

        /*
         * HELPER: addWeapon()
         * -------------------
         * Add one weapon to a test character, with a given subcategory
         * (MAIN_HAND, OFF_HAND, or TWO_HANDED) and COMMON rarity, so the
         * tests below only have to name the weapon and its weight.
         */
        private InventoryItem addWeapon(PlayerCharacter c, String name,
                        ItemSubcategory subcategory, double weight) {
                return service.addItem(c.getId(), name, 1, null,
                                ItemCategory.WEAPON, subcategory, weight, Rarity.COMMON,
                                null, null, null, null, null, List.of());
        }

        /*
         * HELPER: equippedIn()
         * --------------------
         * Find the item in a given slot of a given weapon set, or null when
         * that slot of that set is empty. This is the test version of the
         * paper doll's lookup: the doll shows the item whose equippedSlot
         * matches AND whose equippedSet matches the active set.
         */
        private InventoryItem equippedIn(PlayerCharacter c, EquipmentSlot slot, int set) {
                return c.getItems().stream()
                                .filter(i -> slot.equals(i.getEquippedSlot()))
                                .filter(i -> i.getEquippedSet() != null && i.getEquippedSet() == set)
                                .findFirst().orElse(null);
        }

        /*
         * HELPER: equippedInSlot()
         * ------------------------
         * Find the item in a given slot, whichever set it is in, or null
         * when the slot is empty in both sets. Used for armor, which has
         * no sets: a helmet is either on the head or it is not.
         */
        private InventoryItem equippedInSlot(PlayerCharacter c, EquipmentSlot slot) {
                return c.getItems().stream()
                                .filter(i -> slot.equals(i.getEquippedSlot()))
                                .findFirst().orElse(null);
        }

        /*
         * TEST: newCharacterStartsOnWeaponSetOne()
         * ---------------------------------------
         * A brand-new character starts on Set I. Nobody has flipped the
         * switch yet, so the default must be 1, not 0 and not 2.
         */
        @Test
        void newCharacterStartsOnWeaponSetOne() {
                PlayerCharacter c = newCharacter("Test", 10);
                assertEquals(1, c.getActiveWeaponSet());
        }

        /*
         * TEST: equippingWeaponRecordsTheActiveSet()
         * ------------------------------------------
         * Equipping a sword while on Set I must record Set I on the sword
         * itself (equippedSet 1), next to its MAIN_HAND slot. The set
         * number is what lets the doll tell Set I's sword from Set II's.
         */
        @Test
        void equippingWeaponRecordsTheActiveSet() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addWeapon(c, "Longsword", ItemSubcategory.MAIN_HAND, 3);
                PlayerCharacter updated = service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                InventoryItem equipped = equippedIn(updated, EquipmentSlot.MAIN_HAND, 1);
                assertNotNull(equipped);
                assertEquals(sword.getId(), equipped.getId());
                assertEquals(1, equipped.getEquippedSet());
        }

        /*
         * TEST: switchingToSetTwoHidesSetOneWeapons()
         * -------------------------------------------
         * Equip a sword on Set I, then switch to Set II: the main hand of
         * Set II must be empty, and the sword must still be recorded as
         * Set I's main hand, not deleted and not moved. Switch back to
         * Set I and the sword is there again, because switching never
         * moves an item.
         */
        @Test
        void switchingToSetTwoHidesSetOneWeapons() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addWeapon(c, "Longsword", ItemSubcategory.MAIN_HAND, 3);
                service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);

                PlayerCharacter onTwo = service.switchWeaponSet(c.getId(), 2);
                assertEquals(2, onTwo.getActiveWeaponSet());
                assertNull(equippedIn(onTwo, EquipmentSlot.MAIN_HAND, 2));
                assertNotNull(equippedIn(onTwo, EquipmentSlot.MAIN_HAND, 1));

                PlayerCharacter backOnOne = service.switchWeaponSet(c.getId(), 1);
                assertEquals(1, backOnOne.getActiveWeaponSet());
                assertEquals(sword.getId(),
                                equippedIn(backOnOne, EquipmentSlot.MAIN_HAND, 1).getId());
        }

        /*
         * TEST: equippingWhileOnSetTwoDoesNotDisturbSetOne()
         * -------------------------------------------------
         * The core rule. Equip a longsword on Set I, switch to Set II,
         * equip a battleaxe to the main hand: the longsword must still be
         * Set I's main hand, and the battleaxe must be Set II's. Equipping
         * into one set must never swap out the other set's weapon.
         */
        @Test
        void equippingWhileOnSetTwoDoesNotDisturbSetOne() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addWeapon(c, "Longsword", ItemSubcategory.MAIN_HAND, 3);
                InventoryItem axe = addWeapon(c, "Battleaxe", ItemSubcategory.MAIN_HAND, 4);
                service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                service.switchWeaponSet(c.getId(), 2);
                PlayerCharacter updated = service.equipItem(axe.getId(), EquipmentSlot.MAIN_HAND);

                InventoryItem setOne = equippedIn(updated, EquipmentSlot.MAIN_HAND, 1);
                InventoryItem setTwo = equippedIn(updated, EquipmentSlot.MAIN_HAND, 2);
                assertNotNull(setOne, "Set I must still hold the longsword");
                assertEquals(sword.getId(), setOne.getId());
                assertNotNull(setTwo, "Set II must now hold the battleaxe");
                assertEquals(axe.getId(), setTwo.getId());
        }

        /*
         * TEST: offHandSetsAreIndependent()
         * --------------------------------
         * The off hand has its own two sets, separate from the main hand.
         * A shield in Set I's off hand must survive equipping a dagger
         * into Set II's off hand, and switching back must show the shield
         * again.
         */
        @Test
        void offHandSetsAreIndependent() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem shield = service.addItem(c.getId(), "Shield", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.SHIELD, 6, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                InventoryItem dagger = addWeapon(c, "Dagger", ItemSubcategory.OFF_HAND, 1);
                service.equipItem(shield.getId(), EquipmentSlot.OFF_HAND);
                service.switchWeaponSet(c.getId(), 2);
                PlayerCharacter updated = service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);

                assertEquals(shield.getId(),
                                equippedIn(updated, EquipmentSlot.OFF_HAND, 1).getId());
                assertEquals(dagger.getId(),
                                equippedIn(updated, EquipmentSlot.OFF_HAND, 2).getId());

                PlayerCharacter backOnOne = service.switchWeaponSet(c.getId(), 1);
                assertEquals(shield.getId(),
                                equippedIn(backOnOne, EquipmentSlot.OFF_HAND, 1).getId());
                // Switching back does not unequip Set II: the dagger is still
                // there, just hidden until you flip to Set II again.
                assertEquals(dagger.getId(),
                                equippedIn(backOnOne, EquipmentSlot.OFF_HAND, 2).getId());
        }

        /*
         * TEST: armorIsUnaffectedByWeaponSetSwitch()
         * -----------------------------------------
         * A helmet has no sets: it is the same helmet on Set I and Set II.
         * Equipping it, then switching sets twice, must leave it on the
         * head the whole time, with no set number recorded on it.
         */
        @Test
        void armorIsUnaffectedByWeaponSetSwitch() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem helm = service.addItem(c.getId(), "Horned Helm", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                service.equipItem(helm.getId(), EquipmentSlot.HEAD);
                service.switchWeaponSet(c.getId(), 2);
                PlayerCharacter onTwo = service.switchWeaponSet(c.getId(), 1);

                InventoryItem stillThere = equippedInSlot(onTwo, EquipmentSlot.HEAD);
                assertNotNull(stillThere);
                assertEquals(helm.getId(), stillThere.getId());
                assertNull(stillThere.getEquippedSet(), "armor records no weapon set");
        }

        /*
         * TEST: switchingToAnInvalidSetIsRejected()
         * ----------------------------------------
         * There are exactly two sets. Switching to set 3 (or 0) must throw
         * an error instead of recording a set that does not exist.
         */
        @Test
        void switchingToAnInvalidSetIsRejected() {
                PlayerCharacter c = newCharacter("Test", 10);
                assertThrows(IllegalArgumentException.class,
                                () -> service.switchWeaponSet(c.getId(), 3));
                assertThrows(IllegalArgumentException.class,
                                () -> service.switchWeaponSet(c.getId(), 0));
        }

        /*
         * TEST: unequipClearsWeaponSet()
         * -----------------------------
         * Unequipping a weapon must clear its set as well as its slot: a
         * backpack item belongs to no set, so it must not still claim Set I
         * after it is taken off.
         */
        @Test
        void unequipClearsWeaponSet() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addWeapon(c, "Longsword", ItemSubcategory.MAIN_HAND, 3);
                service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                PlayerCharacter updated = service.unequipItem(sword.getId());
                InventoryItem backpack = updated.getItems().get(0);
                assertNull(backpack.getEquippedSlot());
                assertNull(backpack.getEquippedSet());
        }

        /*
         * TEST: equippingIntoOccupiedSlotOfTheSameSetStillSwaps()
         * ------------------------------------------------------
         * The old swap rule still holds inside one set: equipping a second
         * sword to Set I's main hand, while already on Set I, must swap
         * the first sword back to the backpack (slot and set both empty).
         * Only the OTHER set is protected from swapping, not the same set.
         */
        @Test
        void equippingIntoOccupiedSlotOfTheSameSetStillSwaps() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addWeapon(c, "Longsword", ItemSubcategory.MAIN_HAND, 3);
                InventoryItem axe = addWeapon(c, "Battleaxe", ItemSubcategory.MAIN_HAND, 4);
                service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                PlayerCharacter updated = service.equipItem(axe.getId(), EquipmentSlot.MAIN_HAND);

                InventoryItem oldSword = updated.getItems().stream()
                                .filter(i -> i.getId().equals(sword.getId())).findFirst().orElseThrow();
                assertNull(oldSword.getEquippedSlot());
                assertNull(oldSword.getEquippedSet());
                assertEquals(axe.getId(),
                                equippedIn(updated, EquipmentSlot.MAIN_HAND, 1).getId());
        }
}
