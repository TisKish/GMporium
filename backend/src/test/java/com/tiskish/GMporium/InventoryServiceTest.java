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

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/*
 * WHAT THIS FILE TESTS, IN PLAIN ENGLISH
 * ---------------------------------------
 * This file proves the inventory rules work, using the real database
 * (H2, in memory) instead of fakes: if a rule is wrong, a test here
 * fails. Each test follows the same three steps:
 *   1. ARRANGE: make a test character and give it an item.
 *   2. ACT: call the service the way the app would (equip, use, drop).
 *   3. ASSERT: check the result is what the rule says it should be.
 * @Transactional on the class rolls back every change after each test,
 * so tests never pollute each other: every test starts with a fresh,
 * empty party (plus the seeded characters, which these tests ignore).
 * The two helpers below keep the tests short: newCharacter() makes a
 * test character, and addItem() adds an item to it with subcategory
 * NONE (which the service turns into MAIN_HAND for weapons).
 */
@SpringBootTest
@Transactional
class InventoryServiceTest {

        @Autowired
        private CharacterService service;

        /*
         * HELPER: newCharacter()
         * ----------------------
         * Make a test character with a given name and strength, and save
         * it. Strength matters here because carrying capacity is strength
         * x 15, which the capacity test below checks. Level is 1 and max
         * HP is 30 for every test character: the exact numbers do not
         * matter, they just need to be valid.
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
         * HELPER: addItem()
         * -----------------
         * Add one item to a test character, with subcategory NONE and
         * COMMON rarity, so the tests below only have to name the category
         * and the weight. For a WEAPON this still works: the service turns
         * NONE into MAIN_HAND for weapons, so a sword added this way can
         * be equipped to the main hand. Tests that need a different
         * subcategory (a helmet, a shield) call service.addItem() directly
         * instead, so they can pass the subcategory they need.
         */
        private InventoryItem addItem(PlayerCharacter c, String name, ItemCategory category, double weight) {
                return service.addItem(c.getId(), name, 1, null, category, ItemSubcategory.NONE, weight, Rarity.COMMON,
                                null, null, null, null, null, List.of());
        }

        /*
         * TEST: equipPutsItemInSlot()
         * -------------------------
         * Equipping a sword to the main hand should put MAIN_HAND in its equippedSlot
         * field.
         */
        @Test
        void equipPutsItemInSlot() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                PlayerCharacter updated = service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                assertEquals(EquipmentSlot.MAIN_HAND,
                                updated.getItems().get(0).getEquippedSlot());
        }

        /*
         * TEST: equippingIntoOccupiedSlotSwapsOldItemToBackpack()
         * -----------------------------------------------------
         * Equipping a second weapon into the same slot should swap the first one back
         * to the backpack (its slot becomes empty) instead of deleting it, and the new
         * weapon takes the slot.
         */
        @Test
        void equippingIntoOccupiedSlotSwapsOldItemToBackpack() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                InventoryItem axe = addItem(c, "Battleaxe", ItemCategory.WEAPON, 4);
                service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                PlayerCharacter updated = service.equipItem(axe.getId(), EquipmentSlot.MAIN_HAND);
                assertNull(updated.getItems().stream()
                                .filter(i -> i.getId().equals(sword.getId())).findFirst().orElseThrow()
                                .getEquippedSlot());
                assertEquals(EquipmentSlot.MAIN_HAND,
                                updated.getItems().stream()
                                                .filter(i -> i.getId().equals(axe.getId())).findFirst().orElseThrow()
                                                .getEquippedSlot());
        }

        /*
         * TEST: incompatibleSlotIsRejected()
         * --------------------------------
         * Equipping must be rejected when the item does not fit the slot: a sword
         * cannot go on the head, and a potion cannot be equipped at all. Both attempts
         * should throw an error.
         */
        @Test
        void incompatibleSlotIsRejected() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(sword.getId(), EquipmentSlot.HEAD));
                InventoryItem potion = addItem(c, "Potion of Healing", ItemCategory.POTION, 0.5);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(potion.getId(), EquipmentSlot.MAIN_HAND));
        }

        /*
         * TEST: oneHandedWeaponFitsEitherHand()
         * -----------------------------------
         * Dual-wielding: any one-handed weapon (WEAPON + MAIN_HAND) fits
         * the off hand as well as the main hand, so a dagger can go in
         * either. A two-handed weapon still fits only the main hand: a
         * greatsword in the off hand must be rejected.
         */
        @Test
        void oneHandedWeaponFitsEitherHand() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem dagger = addItem(c, "Dagger", ItemCategory.WEAPON, 1);
                PlayerCharacter updated = service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);
                assertEquals(EquipmentSlot.OFF_HAND,
                                updated.getItems().get(0).getEquippedSlot());
                InventoryItem greatsword = service.addItem(c.getId(), "Greatsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON, null, null, null,
                                null, null, List.of());
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(greatsword.getId(), EquipmentSlot.OFF_HAND));
        }

        /*
         * TEST: offHandWeaponMustBeLight()
         * -------------------------------
         * The dual-wielding rule: a weapon in the off hand must have the
         * "light" tag. A dagger tagged light fits the off hand, the same
         * dagger without the tag is rejected, and a shield needs no tag
         * at all (it is GEAR, not a weapon). The shield case is covered
         * by the shield test below, which still passes with the rule on.
         */
        @Test
        void offHandWeaponMustBeLight() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem dagger = service.addItem(c.getId(), "Dagger", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON, null, null, null,
                                null, null, List.of("light"));
                PlayerCharacter updated = service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);
                assertEquals(EquipmentSlot.OFF_HAND,
                                updated.getItems().get(0).getEquippedSlot());
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(sword.getId(), EquipmentSlot.OFF_HAND));
        }

        @Test
        void twoHandedWeaponBlocksOffHand() {
                // A greatsword in the main hand blocks the off hand: even a
                // light dagger, which normally fits there, is refused.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem greatsword = service.addItem(c.getId(), "Greatsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                InventoryItem dagger = service.addItem(c.getId(), "Dagger", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON,
                                null, null, null, null, null, List.of("light"));
                service.equipItem(greatsword.getId(), EquipmentSlot.MAIN_HAND);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND));
        }

        @Test
        void equippingTwoHandedWeaponUnequipsOffHand() {
                // A dagger in the off hand goes back to the backpack when a
                // greatsword is equipped: the two-hander needs both hands,
                // and the dagger is not deleted, just unequipped.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem dagger = service.addItem(c.getId(), "Dagger", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON,
                                null, null, null, null, null, List.of("light"));
                InventoryItem greatsword = service.addItem(c.getId(), "Greatsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);
                PlayerCharacter updated = service.equipItem(greatsword.getId(), EquipmentSlot.MAIN_HAND);
                InventoryItem backInPack = updated.getItems().stream()
                                .filter(i -> i.getName().equals("Dagger")).findFirst().orElseThrow();
                assertNull(backInPack.getEquippedSlot());
                InventoryItem inHand = updated.getItems().stream()
                                .filter(i -> i.getName().equals("Greatsword")).findFirst().orElseThrow();
                assertEquals(EquipmentSlot.MAIN_HAND, inHand.getEquippedSlot());
        }

        @Test
        void unequippingTwoHandedWeaponUnblocksOffHand() {
                // The block is read from what is in the main hand right now,
                // not stored: once the greatsword comes off, the dagger fits
                // the off hand again.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem greatsword = service.addItem(c.getId(), "Greatsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                InventoryItem dagger = service.addItem(c.getId(), "Dagger", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON,
                                null, null, null, null, null, List.of("light"));
                service.equipItem(greatsword.getId(), EquipmentSlot.MAIN_HAND);
                service.unequipItem(greatsword.getId());
                PlayerCharacter updated = service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);
                assertEquals(EquipmentSlot.OFF_HAND,
                                updated.getItems().stream()
                                                .filter(i -> i.getName().equals("Dagger")).findFirst().orElseThrow()
                                                .getEquippedSlot());
        }

        @Test
        void twoHandedWeaponInOtherSetDoesNotBlock() {
                // The block follows the ACTIVE set. Set I holds a longsword
                // and a dagger; Set II holds a greatsword. On Set II the off
                // hand is blocked, but switching back to Set I leaves the
                // dagger exactly where it was.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem longsword = service.addItem(c.getId(), "Longsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 3, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                InventoryItem dagger = service.addItem(c.getId(), "Dagger", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON,
                                null, null, null, null, null, List.of("light"));
                InventoryItem greatsword = service.addItem(c.getId(), "Greatsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                service.equipItem(longsword.getId(), EquipmentSlot.MAIN_HAND);
                service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND);
                service.switchWeaponSet(c.getId(), 2);
                service.equipItem(greatsword.getId(), EquipmentSlot.MAIN_HAND);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(dagger.getId(), EquipmentSlot.OFF_HAND));
                PlayerCharacter back = service.switchWeaponSet(c.getId(), 1);
                assertEquals(EquipmentSlot.OFF_HAND,
                                back.getItems().stream()
                                                .filter(i -> i.getName().equals("Dagger")).findFirst().orElseThrow()
                                                .getEquippedSlot());
        }

        @Test
        void unequipClearsSlot() {
                PlayerCharacter c = newCharacter("Test", 10);
                // A helmet that can actually go on the head: GEAR + HEAD.
                // (The old helper passes NONE, and NONE fits no slot.)
                InventoryItem helm = service.addItem(c.getId(), "Helmet", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.HEAD, 2, Rarity.COMMON, null, null, null, null, null,
                                List.of());
                service.equipItem(helm.getId(), EquipmentSlot.HEAD);
                PlayerCharacter updated = service.unequipItem(helm.getId());
                assertNull(updated.getItems().get(0).getEquippedSlot());
        }

        /*
         * TEST: useConsumableDecrementsAndRemovesAtZero()
         * ---------------------------------------------
         * Using a potion from a stack of 2 should leave 1, and using the last one
         * should remove the stack entirely, so the inventory is empty afterwards.
         */
        @Test
        void useConsumableDecrementsAndRemovesAtZero() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem potions = service.addItem(c.getId(), "Potion of Healing", 2, null,
                                ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON, null, null, null, null,
                                null, List.of());
                PlayerCharacter afterOne = service.useItem(potions.getId());
                assertEquals(1, afterOne.getItems().get(0).getQuantity());
                PlayerCharacter afterTwo = service.useItem(potions.getId());
                assertTrue(afterTwo.getItems().isEmpty());
        }

        /*
         * TEST: useNonConsumableIsRejected()
         * --------------------------------
         * Using an item only works for consumables. Trying to 'use' a sword should
         * throw an error.
         */
        @Test
        void useNonConsumableIsRejected() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                assertThrows(IllegalArgumentException.class, () -> service.useItem(sword.getId()));
        }

        /*
         * TEST: addItemDefaultsCategoryWeightAndRarity()
         * --------------------------------------------
         * Adding an item with no category and no rarity should fill in the defaults:
         * category MISC and rarity COMMON.
         */
        @Test
        void addItemDefaultsCategoryWeightAndRarity() {
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem item = service.addItem(c.getId(), "Odd Rock", 1, null, null, null, 0, null, null, null,
                                null, null, null, List.of());
                assertEquals(ItemCategory.MISC, item.getCategory());
                assertEquals(Rarity.COMMON, item.getRarity());
        }

        /*
         * TEST: carryingCapacityIsStrengthTimesFifteen()
         * --------------------------------------------
         * Carrying capacity is strength x 15 lb. A character with strength 18 can carry
         * 270 lb.
         */
        @Test
        void carryingCapacityIsStrengthTimesFifteen() {
                PlayerCharacter c = newCharacter("Test", 18);
                assertEquals(270, c.getCarryingCapacity());
        }

        /*
         * TEST: totalWeightSumsWeightTimesQuantity()
         * ----------------------------------------
         * Total weight is the sum of weight x quantity over every item: a 10 lb rope
         * plus 5 torches at 1 lb each is 15 lb.
         */
        @Test
        void totalWeightSumsWeightTimesQuantity() {
                PlayerCharacter c = newCharacter("Test", 10);
                service.addItem(c.getId(), "Rope", 1, null, ItemCategory.GEAR, ItemSubcategory.NONE, 10, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                service.addItem(c.getId(), "Torch", 5, null, ItemCategory.GEAR, ItemSubcategory.NONE, 1, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                assertEquals(15, service.findById(c.getId()).getTotalWeight());
        }

        /*
         * SUBCATEGORY RULE TESTS
         * ----------------------
         * These prove the new (category, subcategory) slot rules. Each test
         * creates an item with a specific pair and tries to equip it to a
         * slot, checking it either lands there or is rejected.
         */

        @Test
        void gearHeadHelmetEquipsToHeadSlot() {
                // The helmet example: GEAR + HEAD fits the HEAD slot.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem helm = service.addItem(c.getId(), "Horned Helm", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON, null, null, null, null, null,
                                List.of());
                PlayerCharacter updated = service.equipItem(helm.getId(), EquipmentSlot.HEAD);
                assertEquals(EquipmentSlot.HEAD,
                                updated.getItems().get(0).getEquippedSlot());
        }

        @Test
        void gearClothingEquipsToClothesSlot() {
                // The clothes example: GEAR + CLOTHING fits the CLOTHES slot.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem robe = service.addItem(c.getId(), "Traveler's Robe", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.CLOTHING, 2, Rarity.COMMON, null, null, null, null,
                                null, List.of());
                PlayerCharacter updated = service.equipItem(robe.getId(), EquipmentSlot.CLOTHES);
                assertEquals(EquipmentSlot.CLOTHES,
                                updated.getItems().get(0).getEquippedSlot());
        }

        @Test
        void gearHeadCannotEquipToClothesSlot() {
                // Same category (GEAR), wrong subcategory (HEAD, not CLOTHING),
                // so the helmet is refused by the CLOTHES slot.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem helm = service.addItem(c.getId(), "Horned Helm", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON, null, null, null, null, null,
                                List.of());
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(helm.getId(), EquipmentSlot.CLOTHES));
        }

        @Test
        void gearChestCannotEquipToHeadSlot() {
                // Same category (GEAR), wrong subcategory (CHEST, not HEAD).
                // The pair matters, not the category alone.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem chest = service.addItem(c.getId(), "Breastplate", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.CHEST, 5, Rarity.COMMON, null, null, null, null,
                                null, List.of());
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(chest.getId(), EquipmentSlot.HEAD));
        }

        @Test
        void weaponCannotEquipToHeadSlot() {
                // A sword is WEAPON + MAIN_HAND. It fits a hand, never a head.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                assertThrows(IllegalArgumentException.class,
                                () -> service.equipItem(sword.getId(), EquipmentSlot.HEAD));
        }

        @Test
        void armorShieldEquipsToOffHand() {
                // A shield is GEAR + SHIELD, and the off-hand slot accepts it.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem shield = service.addItem(c.getId(), "Shield", 1, null,
                                ItemCategory.GEAR, ItemSubcategory.SHIELD, 6, Rarity.COMMON, null, null, null, null,
                                null, List.of());
                PlayerCharacter updated = service.equipItem(shield.getId(), EquipmentSlot.OFF_HAND);
                assertEquals(EquipmentSlot.OFF_HAND,
                                updated.getItems().get(0).getEquippedSlot());
        }

        @Test
        void treasureRingEquipsToEitherRingSlot() {
                // A ring is TREASURE + RING, and both ring slots accept it.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem ring = service.addItem(c.getId(), "Ring of Protection", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.RING, 0.1, Rarity.RARE, null, null, null, null,
                                null, List.of());
                PlayerCharacter updated = service.equipItem(ring.getId(), EquipmentSlot.RING_2);
                assertEquals(EquipmentSlot.RING_2,
                                updated.getItems().get(0).getEquippedSlot());
        }

        @Test
        void weaponWithNoSubcategoryDefaultsToMainHand() {
                // The addItem helper above passes NONE for weapons, and the
                // service normalises that to MAIN_HAND, so the sword still equips.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
                assertEquals(ItemSubcategory.MAIN_HAND, sword.getSubcategory());
                PlayerCharacter updated = service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
                assertEquals(EquipmentSlot.MAIN_HAND,
                                updated.getItems().get(0).getEquippedSlot());
        }

        /*
         * ITEM DETAIL TESTS (DESCRIPTION, PRICE, TAGS)
         * -------------------------------------------
         * These prove the detail-sheet fields are saved and read back.
         * Each test creates an item with a description, a price, and tags,
         * then checks the saved item carries exactly those values.
         */

        @Test
        void descriptionEffectPriceAndTagsAreSaved() {
                // A potion with all the detail fields filled in: flavor text,
                // effect text, price, and tags, each saved in its own place.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem potion = service.addItem(c.getId(), "Potion of Healing", 1, null,
                                ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                                "A red liquid in a small glass vial.",
                                "Restores 2d4+2 hit points when drunk.",
                                new BigDecimal("50"), null, null, List.of("healing", "potion"));
                assertEquals("A red liquid in a small glass vial.", potion.getDescription());
                assertEquals("Restores 2d4+2 hit points when drunk.", potion.getEffectText());
                assertEquals(new BigDecimal("50"), potion.getPrice());
                assertEquals(2, potion.getTags().size());
                assertTrue(potion.getTags().stream().map(tag -> tag.getName()).toList().contains("healing"));
        }

        @Test
        void chargesAreSavedAndStartFull() {
                // A wand added with a max of 7 charges and no starting count
                // starts full: max 7, current 7.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem wand = service.addItem(c.getId(), "Wand of Fireballs", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.RARE,
                                null, null, null, 7, null, List.of());
                assertEquals(7, wand.getMaxCharges());
                assertEquals(7, wand.getCurrentCharges());
        }

        @Test
        void chargesLeftCanStartBelowMax() {
                // A half-spent wand found on the road: max 7, current 3.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem wand = service.addItem(c.getId(), "Wand of Fireballs", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.RARE,
                                null, null, null, 7, 3, List.of());
                assertEquals(7, wand.getMaxCharges());
                assertEquals(3, wand.getCurrentCharges());
        }

        @Test
        void useChargeSpendsOneCharge() {
                // Spending a charge drops the count by 1, and the quantity
                // (how many wands) never changes.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem wand = service.addItem(c.getId(), "Wand of Fireballs", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.RARE,
                                null, null, null, 7, null, List.of());
                PlayerCharacter updated = service.useCharge(wand.getId());
                InventoryItem spent = updated.getItems().get(0);
                assertEquals(6, spent.getCurrentCharges());
                assertEquals(1, spent.getQuantity());
        }

        @Test
        void useChargeAtZeroIsRejected() {
                // A one-charge wand spends its last charge, then refuses the
                // next one. The wand itself stays in the backpack, empty.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem wand = service.addItem(c.getId(), "Wand of Magic Missiles", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.UNCOMMON,
                                null, null, null, 1, null, List.of());
                service.useCharge(wand.getId());
                assertThrows(IllegalArgumentException.class, () -> service.useCharge(wand.getId()));
        }

        @Test
        void useChargeOnItemWithoutChargesIsRejected() {
                // A sword has no charges at all, so there is nothing to spend.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem sword = service.addItem(c.getId(), "Longsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 3, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                assertThrows(IllegalArgumentException.class, () -> service.useCharge(sword.getId()));
        }

        @Test
        void refillChargesRestoresToFull() {
                // Two charges spent, then a refill brings the wand back to 7.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem wand = service.addItem(c.getId(), "Wand of Fireballs", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.RARE,
                                null, null, null, 7, null, List.of());
                service.useCharge(wand.getId());
                service.useCharge(wand.getId());
                PlayerCharacter updated = service.refillCharges(wand.getId());
                assertEquals(7, updated.getItems().get(0).getCurrentCharges());
        }

        @Test
        void refillAllChargesRefillsEveryChargedItem() {
                // Two wands, both partly spent, plus a sword with no charges.
                // One refill-all brings both wands back to full and leaves
                // the sword exactly as it was (still no charges at all).
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem fireballs = service.addItem(c.getId(), "Wand of Fireballs", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.RARE,
                                null, null, null, 7, null, List.of());
                InventoryItem missiles = service.addItem(c.getId(), "Wand of Magic Missiles", 1, null,
                                ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.UNCOMMON,
                                null, null, null, 3, null, List.of());
                InventoryItem sword = service.addItem(c.getId(), "Longsword", 1, null,
                                ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 3, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                service.useCharge(fireballs.getId());
                service.useCharge(missiles.getId());
                service.useCharge(missiles.getId());
                PlayerCharacter updated = service.refillAllCharges(c.getId());
                // Look the items up by name: the list order is not part of
                // the promise, so the test must not depend on which index a
                // wand landed at.
                InventoryItem refilledFireballs = updated.getItems().stream()
                                .filter(i -> i.getName().equals("Wand of Fireballs")).findFirst().orElseThrow();
                InventoryItem refilledMissiles = updated.getItems().stream()
                                .filter(i -> i.getName().equals("Wand of Magic Missiles")).findFirst().orElseThrow();
                InventoryItem untouchedSword = updated.getItems().stream()
                                .filter(i -> i.getName().equals("Longsword")).findFirst().orElseThrow();
                assertEquals(7, refilledFireballs.getCurrentCharges());
                assertEquals(3, refilledMissiles.getCurrentCharges());
                assertNull(untouchedSword.getMaxCharges());
                assertNull(untouchedSword.getCurrentCharges());
        }

        @Test
        void setQuantityChangesTheCount() {
                // A stack of 5 rations drops to 3, and nothing else changes:
                // the item stays in the backpack, only its count moves.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem rations = service.addItem(c.getId(), "Rations", 5, null,
                                ItemCategory.FOOD, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                PlayerCharacter updated = service.setQuantity(rations.getId(), 3);
                assertEquals(3, updated.getItems().get(0).getQuantity());
                assertEquals("Rations", updated.getItems().get(0).getName());
        }

        @Test
        void setQuantityToZeroRemovesTheStack() {
                // Setting the count to 0 removes the stack entirely, the same
                // as using the last potion: a stack of zero is not a stack.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem rations = service.addItem(c.getId(), "Rations", 2, null,
                                ItemCategory.FOOD, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                PlayerCharacter updated = service.setQuantity(rations.getId(), 0);
                assertTrue(updated.getItems().isEmpty());
        }

        @Test
        void setQuantityRejectsNegative() {
                // A stack cannot hold fewer than zero.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem rations = service.addItem(c.getId(), "Rations", 5, null,
                                ItemCategory.FOOD, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                null, null, null, null, null, List.of());
                assertThrows(IllegalArgumentException.class, () -> service.setQuantity(rations.getId(), -1));
        }

        @Test
        void sameTagNameIsReusedNotDuplicated() {
                // Two different potions both tagged "healing" must point at the
                // SAME tag row (same id), not two rows with the same name. That
                // is what keeps the tags table clean as the party adds items.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem first = service.addItem(c.getId(), "Potion of Healing", 1, null,
                                ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                                null, null, null, null, null, List.of("healing"));
                InventoryItem second = service.addItem(c.getId(), "Potion of Greater Healing", 1, null,
                                ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.UNCOMMON,
                                null, null, null, null, null, List.of("healing"));
                Long firstTagId = first.getTags().iterator().next().getId();
                Long secondTagId = second.getTags().iterator().next().getId();
                assertEquals(firstTagId, secondTagId);
        }

        @Test
        void tagNamesAreLowercasedTrimmedAndDeduplicated() {
                // "Healing", " healing ", and "healing" are the same tag, so
                // adding all three spellings must leave exactly one tag on the
                // item, stored lowercase with no spaces.
                PlayerCharacter c = newCharacter("Test", 10);
                InventoryItem potion = service.addItem(c.getId(), "Potion of Healing", 1, null,
                                ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                                null, null, null, null, null,
                                List.of("Healing", " healing ", "healing", "  ", "potion"));
                assertEquals(2, potion.getTags().size());
                assertTrue(potion.getTags().stream().map(tag -> tag.getName()).toList().contains("healing"));
                assertTrue(potion.getTags().stream().map(tag -> tag.getName()).toList().contains("potion"));
        }

        @Test
        void negativePriceIsRejected() {
                // Money cannot be negative: an item priced at -5 gold makes no
                // sense, so adding one must throw an error.
                PlayerCharacter c = newCharacter("Test", 10);
                assertThrows(IllegalArgumentException.class,
                                () -> service.addItem(c.getId(), "Cursed Coin", 1, null,
                                                ItemCategory.TREASURE, ItemSubcategory.NONE, 0.1, Rarity.COMMON,
                                                null, null, new BigDecimal("-5"), null, null, List.of()));
        }
}
