package com.tiskish.GMporium;

import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.service.CharacterService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Inventory rules, same style as CharacterServiceTest: real H2, rolled
 * back after each test. The equip-swap and consumable-removal rules are
 * the ones most likely to regress, so they get explicit tests.
 */
@SpringBootTest
@Transactional
class InventoryServiceTest {

    @Autowired
    private CharacterService service;

    private PlayerCharacter newCharacter(String name, int strength) {
        PlayerCharacter c = new PlayerCharacter();
        c.setName(name);
        c.setCharacterClass("Fighter");
        c.setLevel(1);
        c.setMaxHp(30);
        c.getAbilityScores().setStrength(strength);
        return service.create(c);
    }

    private InventoryItem addItem(PlayerCharacter c, String name, ItemCategory category, double weight) {
        return service.addItem(c.getId(), name, 1, null, category, weight, Rarity.COMMON);
    }

    @Test
    void equipPutsItemInSlot() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
        PlayerCharacter updated = service.equipItem(sword.getId(), EquipmentSlot.MAIN_HAND);
        assertEquals(EquipmentSlot.MAIN_HAND,
                updated.getItems().get(0).getEquippedSlot());
    }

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

    @Test
    void incompatibleSlotIsRejected() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
        assertThrows(IllegalArgumentException.class,
                () -> service.equipItem(sword.getId(), EquipmentSlot.HEAD));
        InventoryItem potion = addItem(c, "Healing Potion", ItemCategory.POTION, 0.5);
        assertThrows(IllegalArgumentException.class,
                () -> service.equipItem(potion.getId(), EquipmentSlot.MAIN_HAND));
    }

    @Test
    void unequipClearsSlot() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem helm = addItem(c, "Helmet", ItemCategory.GEAR, 2);
        service.equipItem(helm.getId(), EquipmentSlot.HEAD);
        PlayerCharacter updated = service.unequipItem(helm.getId());
        assertNull(updated.getItems().get(0).getEquippedSlot());
    }

    @Test
    void useConsumableDecrementsAndRemovesAtZero() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem potions = service.addItem(c.getId(), "Healing Potion", 2, null,
                ItemCategory.POTION, 0.5, Rarity.COMMON);
        PlayerCharacter afterOne = service.useItem(potions.getId());
        assertEquals(1, afterOne.getItems().get(0).getQuantity());
        PlayerCharacter afterTwo = service.useItem(potions.getId());
        assertTrue(afterTwo.getItems().isEmpty());
    }

    @Test
    void useNonConsumableIsRejected() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem sword = addItem(c, "Longsword", ItemCategory.WEAPON, 3);
        assertThrows(IllegalArgumentException.class, () -> service.useItem(sword.getId()));
    }

    @Test
    void addItemDefaultsCategoryWeightAndRarity() {
        PlayerCharacter c = newCharacter("Test", 10);
        InventoryItem item = service.addItem(c.getId(), "Odd Rock", 1, null, null, 0, null);
        assertEquals(ItemCategory.MISC, item.getCategory());
        assertEquals(Rarity.COMMON, item.getRarity());
    }

    @Test
    void carryingCapacityIsStrengthTimesFifteen() {
        PlayerCharacter c = newCharacter("Test", 18);
        assertEquals(270, c.getCarryingCapacity());
    }

    @Test
    void totalWeightSumsWeightTimesQuantity() {
        PlayerCharacter c = newCharacter("Test", 10);
        service.addItem(c.getId(), "Rope", 1, null, ItemCategory.GEAR, 10, Rarity.COMMON);
        service.addItem(c.getId(), "Torch", 5, null, ItemCategory.GEAR, 1, Rarity.COMMON);
        assertEquals(15, service.findById(c.getId()).getTotalWeight());
    }
}
