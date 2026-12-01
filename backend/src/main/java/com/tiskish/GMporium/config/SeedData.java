package com.tiskish.GMporium.config;

import com.tiskish.GMporium.model.AbilityScores;
import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.model.TrackedResource;
import com.tiskish.GMporium.repository.CharacterRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/*
 * WHAT THIS FILE DOES, IN PLAIN ENGLISH
 * --------------------------------------
 * This file fills the empty database with your actual party the first
 * time the app starts, so you can log in and see real characters and
 * real gear immediately instead of a blank screen. It only runs when
 * the database is empty: if characters already exist, it does nothing
 * and returns right away (see the check at the top of run()).
 *
 * HOW TO READ AN addItem() LINE
 * -----------------------------
 * Every item is added with one long line, and the arguments always go
 * in the same order. Read a line left to right like a sentence:
 *   addItem(who, "name", how many, "notes",
 *           category, subcategory, weight in lb, rarity, slot or null)
 * For example:
 *   addItem(etsuko, "Horned Helm", 1, null,
 *           ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON, null)
 * means: give Etsuko 1 Horned Helm, no notes, category GEAR,
 * subcategory HEAD, 3 lb, COMMON rarity, and do NOT equip it yet
 * (the last value is null, which means "backpack, not worn"). When
 * the last value is a slot instead, like EquipmentSlot.MAIN_HAND,
 * the item starts out equipped in that slot.
 * The (category, subcategory) pair is what decides which slot an item
 * can go into later. A helmet is GEAR + HEAD, so it fits the head
 * slot. A rope is GEAR + NONE, so it fits no slot at all.
 *
 * THE STATS BELOW ARE PLACEHOLDERS
 * --------------------------------
 * I don't know your party's real numbers, so the ability scores and
 * HP below are best guesses. Fix them in the app once the edit screen
 * exists, or edit this file and restart. H2 is in-memory, so edits
 * apply on the next boot: the database is rebuilt from this file
 * every time the backend restarts.
 */
@Component
public class SeedData implements CommandLineRunner {

    /*
     * THE DATABASE HELPER
     * -------------------
     * Spring hands us one CharacterRepository when this class is
     * created. That is the tool we use to count the characters already
     * saved and to save the new ones at the end of run(). We store it
     * in this field so run() and the helpers below can use it.
     */
    private final CharacterRepository characters;

    /*
     * THE CONSTRUCTOR
     * ---------------
     * Spring calls this once at startup and passes in the repository.
     * We store it in the field above. There is nothing else to do here.
     */
    public SeedData(CharacterRepository characters) {
        this.characters = characters;
    }

    /*
     * run(): SEED THE PARTY, ONCE
     * ---------------------------
     * Spring runs this method automatically when the app starts,
     * because this class implements CommandLineRunner. (@Transactional
     * means all the saves below happen as one database step.)
     * First, count the characters already in the database. If there
     * is even one, the party was already seeded on an earlier start,
     * so return immediately and change nothing. That is what makes
     * seeding safe to run on every start: it never duplicates anyone.
     * If the database is empty, build the four characters below, give
     * each one resources and items, and save all four at the end.
     * Each character block follows the same shape: create the
     * character, add its resources, add its items, in that order.
     */
    @Override
    @Transactional
    public void run(String... args) {
        if (characters.count() > 0) {
            return; // already seeded, do nothing
        }

        /*
         * URI (owner login "uri")
         * -----------------------
         * Grave Cleric / Warlock. His gear shows three different pairs:
         * Mace is WEAPON + MAIN_HAND (starts in his main hand), Shield
         * is GEAR + SHIELD (starts in his off hand), Holy Symbol is
         * TREASURE + NECK (starts around his neck). His potions are
         * POTION + NONE, so they can never be equipped.
         */

        PlayerCharacter uri = character("Uri", "Hexblood/Eladrin", "Grave Cleric / Pact of the Hag Warlock",
                6, "uri", 45, scores(10, 14, 14, 12, 18, 14));
        addResource(uri, "Channel Divinity", 2);
        addResource(uri, "Pact Spell Slots", 2);
        addItem(uri, "Mace", 1, null, ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 4, Rarity.COMMON,
                EquipmentSlot.MAIN_HAND);
        addItem(uri, "Shield", 1, "+2 AC", ItemCategory.GEAR, ItemSubcategory.SHIELD, 6, Rarity.COMMON,
                EquipmentSlot.OFF_HAND);
        addItem(uri, "Holy Symbol", 1, "Spellcasting focus", ItemCategory.TREASURE, ItemSubcategory.NECK, 1,
                Rarity.COMMON, EquipmentSlot.NECK);
        addItem(uri, "Healing Potion", 2, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                null);

        /*
         * ETSUKO (owner login "etsuko")
         * ----------------------------
         * Eldritch Knight Fighter. Her Longsword is WEAPON + MAIN_HAND
         * and her Chain Mail is GEAR + CHEST, both starting equipped.
         * Her Horned Helm is the subcategory example: GEAR + HEAD, and
         * it starts UNEQUIPPED (null slot), so you can equip it to the
         * head slot from the Equipment screen and watch the rule work.
         * Her rope and rations are GEAR + NONE, so they stay in the pack.
         */
        PlayerCharacter etsuko = character("Etsuko", "Half-orc/Half-oni", "Eldritch Knight Fighter",
                6, "etsuko", 58, scores(18, 14, 16, 12, 10, 8));
        addResource(etsuko, "Action Surge", 1);
        addResource(etsuko, "Second Wind", 1);
        addItem(etsuko, "Longsword", 1, "Sharpened, etched with oni script", ItemCategory.WEAPON,
                ItemSubcategory.MAIN_HAND, 3, Rarity.UNCOMMON, EquipmentSlot.MAIN_HAND);
        addItem(etsuko, "Chain Mail", 1, null, ItemCategory.GEAR, ItemSubcategory.CHEST, 55, Rarity.COMMON,
                EquipmentSlot.CHEST);
        // Example of the new subcategory rule: a helmet is GEAR + HEAD, so it fits the
        // head slot.
        // It starts unequipped (null slot), so it can be equipped from the Equipment
        // screen.
        addItem(etsuko, "Horned Helm", 1, null, ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON, null);
        addItem(etsuko, "Rope (50 ft)", 1, null, ItemCategory.GEAR, ItemSubcategory.NONE, 10, Rarity.COMMON, null);
        addItem(etsuko, "Rations", 3, null, ItemCategory.GEAR, ItemSubcategory.NONE, 2, Rarity.COMMON, null);
        addItem(etsuko, "Healing Potion", 1, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                null);

        /*
         * JELLY (owner login "jelly")
         * ---------------------------
         * Druid / Warlock. Her Quarterstaff is WEAPON + TWO_HANDED, so
         * it fits the main-hand slot (two-handed weapons go there for
         * now). Her Leather GEAR is GEAR + CHEST. Her herbalism kit
         * is TOOL + NONE, so it is backpack only.
         */
        PlayerCharacter jelly = character("Jelly", "Satyr", "Circle of Roses Druid / Pact of the Old Wood Warlock",
                6, "jelly", 44, scores(10, 14, 14, 12, 18, 16));
        addResource(jelly, "Wild Shape", 2);
        addResource(jelly, "Druid Spell Slots (3rd)", 2);
        addItem(jelly, "Quarterstaff", 1, "Oak, carved with roses", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 4,
                Rarity.COMMON, EquipmentSlot.MAIN_HAND);
        addItem(jelly, "Leather Armor", 1, null, ItemCategory.GEAR, ItemSubcategory.CHEST, 10, Rarity.COMMON,
                EquipmentSlot.CHEST);
        addItem(jelly, "Herbalism Kit", 1, null, ItemCategory.TOOL, ItemSubcategory.NONE, 3, Rarity.COMMON, null);
        addItem(jelly, "Healing Potion", 1, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                null);

        /*
         * ODESSA (owner login "odessa")
         * -----------------------------
         * Swarmkeeper Ranger. Her Longbow is WEAPON + TWO_HANDED in her
         * main hand, and her Shortsword is WEAPON + OFF_HAND in her off
         * hand: the two hand subcategories are different on purpose, so
         * the pair shows up in both hand slots. Her arrows and thieves'
         * tools are GEAR / TOOL + NONE, so they stay in the pack.
         */
        PlayerCharacter odessa = character("Odessa", "Halfling", "Swarmkeeper Ranger",
                6, "odessa", 48, scores(12, 18, 14, 10, 16, 10));
        addResource(odessa, "Favored Foe", 4);
        addResource(odessa, "Spell Slots (2nd)", 2);
        addItem(odessa, "Longbow", 1, "Fey-touched yew", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 2,
                Rarity.UNCOMMON, EquipmentSlot.MAIN_HAND);
        addItem(odessa, "Shortsword", 1, null, ItemCategory.WEAPON, ItemSubcategory.OFF_HAND, 2, Rarity.COMMON,
                EquipmentSlot.OFF_HAND);
        addItem(odessa, "Arrows", 20, null, ItemCategory.GEAR, ItemSubcategory.NONE, 0.05, Rarity.COMMON, null);
        addItem(odessa, "Thieves' Tools", 1, null, ItemCategory.TOOL, ItemSubcategory.NONE, 1, Rarity.COMMON, null);
        addItem(odessa, "Healing Potion", 2, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                null);

        /*
         * SAVE ALL FOUR CHARACTERS
         * ------------------------
         * Saving a character also saves its resources and items, because
         * PlayerCharacter links to them with cascade = ALL. That is why
         * the helpers below only attach things to the character object
         * and never save them one by one: one save per character is
         * enough for the whole sheet.
         */
        characters.save(uri);
        characters.save(etsuko);
        characters.save(jelly);
        characters.save(odessa);
    }

    /*
     * HELPER: character()
     * -------------------
     * Build one character object from its basic facts, without saving
     * it yet. The arguments, in order, are: name, race, class, level,
     * owner login name, maximum HP, and the six ability scores.
     * The owner is important: it must match the player's login name
     * exactly (for example "uri"), because the per-player rules compare
     * the login name with this field. A new character starts at full
     * HP (current HP = maximum HP). Saving happens later, in run().
     */
    private PlayerCharacter character(String name, String race, String clazz, int level,
            String owner, int maxHp, AbilityScores scores) {
        PlayerCharacter c = new PlayerCharacter();
        c.setName(name);
        c.setRace(race);
        c.setCharacterClass(clazz);
        c.setLevel(level);
        c.setOwnerUsername(owner);
        c.setMaxHp(maxHp);
        c.setCurrentHp(maxHp);
        c.setAbilityScores(scores);
        return c;
    }

    /*
     * HELPER: scores()
     * ---------------
     * A shortcut so the character blocks above stay readable. Instead
     * of building an AbilityScores object by hand six times, you write
     * scores(10, 14, 14, 12, 18, 14) and get the six scores in the
     * standard order: strength, dexterity, constitution, intelligence,
     * wisdom, charisma. It just fills in the six fields and returns
     * the finished object.
     */
    private AbilityScores scores(int str, int dex, int con, int intel, int wis, int cha) {
        AbilityScores s = new AbilityScores();
        s.setStrength(str);
        s.setDexterity(dex);
        s.setConstitution(con);
        s.setIntelligence(intel);
        s.setWisdom(wis);
        s.setCharisma(cha);
        return s;
    }

    /*
     * HELPER: addResource()
     * ---------------------
     * Attach one tracked resource (a spell slot, Wild Shape, Action
     * Surge) to a character. The new resource starts full (current =
     * maximum). It is attached to the character's list only; it is
     * saved when the character is saved at the end of run().
     */
    private void addResource(PlayerCharacter c, String name, int max) {
        TrackedResource r = new TrackedResource();
        r.setName(name);
        r.setMax(max);
        r.setCurrent(max);
        r.setCharacter(c);
        c.getResources().add(r);
    }

    /*
     * HELPER: addItem()
     * -----------------
     * Attach one inventory item to a character. The arguments, in
     * order, are: the character, the item name, how many of them,
     * notes (or null for none), the category, the subcategory, the
     * weight of ONE unit in pounds, the rarity, and the slot it starts
     * equipped in (or null for "backpack, not worn"). It fills in the
     * item's fields one by one, links it to the character, and adds it
     * to the character's item list. Like addResource(), it does not
     * save anything itself: the character save at the end of run()
     * saves the items too.
     */
    private void addItem(PlayerCharacter c, String name, int quantity, String notes,
            ItemCategory category, ItemSubcategory subcategory,
            double weight, Rarity rarity, EquipmentSlot slot) {
        InventoryItem i = new InventoryItem();
        i.setName(name);
        i.setQuantity(quantity);
        i.setNotes(notes);
        i.setCategory(category);
        i.setSubcategory(subcategory);
        i.setWeight(weight);
        i.setRarity(rarity);
        i.setEquippedSlot(slot);
        i.setCharacter(c);
        c.getItems().add(i);
    }
}
