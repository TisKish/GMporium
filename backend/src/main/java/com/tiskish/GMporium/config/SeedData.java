package com.tiskish.GMporium.config;

import com.tiskish.GMporium.model.AbilityScores;
import com.tiskish.GMporium.model.AppUser;
import com.tiskish.GMporium.model.CatalogItem;
import com.tiskish.GMporium.model.EquipmentSlot;
import com.tiskish.GMporium.model.InventoryItem;
import com.tiskish.GMporium.model.ItemCategory;
import com.tiskish.GMporium.model.ItemSubcategory;
import com.tiskish.GMporium.model.PlayerCharacter;
import com.tiskish.GMporium.model.Rarity;
import com.tiskish.GMporium.model.Tag;
import com.tiskish.GMporium.model.TrackedResource;
import com.tiskish.GMporium.model.UserRole;
import com.tiskish.GMporium.repository.AppUserRepository;
import com.tiskish.GMporium.repository.CatalogItemRepository;
import com.tiskish.GMporium.repository.CharacterRepository;
import com.tiskish.GMporium.repository.TagRepository;
import com.tiskish.GMporium.model.Recipe;
import com.tiskish.GMporium.model.RecipeIngredient;
import com.tiskish.GMporium.repository.RecipeRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.boot.CommandLineRunner;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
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
 *           category, subcategory, weight in lb, rarity,
 *           "description", price in gold, List.of("tag", "tag"),
 *           slot or null)
 * For example:
 *   addItem(etsuko, "Horned Helm", 1, null,
 *           ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON,
 *           "A horned helm...", new BigDecimal("12"), List.of("armor", "helmet"), null)
 * means: give Etsuko 1 Horned Helm, no notes, category GEAR,
 * subcategory HEAD, 3 lb, COMMON rarity, that description, 12 gold,
 * tagged "armor" and "helmet", and do NOT equip it yet (the last
 * value is null, which means "backpack, not worn"). When the last
 * value is a slot instead, like EquipmentSlot.MAIN_HAND, the item
 * starts out equipped in that slot.
 * The (category, subcategory) pair is what decides which slot an item
 * can go into later. A helmet is GEAR + HEAD, so it fits the head
 * slot. A rope is GEAR + NONE, so it fits no slot at all.
 *
 * THE STATS BELOW ARE PLACEHOLDERS
 * --------------------------------
 * I don't know your party's real numbers, so the ability scores and
 * HP below are best guesses. They only take effect on a FRESH database:
 * with Postgres, the seeded rows persist, so editing this file and
 * restarting does NOT change rows that already exist (that is the whole
 * point of a real database). To change a seeded character after the
 * first boot, edit it in the app once the edit screen exists, or change
 * the row in the database directly. To re-seed from scratch, wipe the
 * database volume (`docker compose down -v`) and start again.
 */
@Component
public class SeedData implements CommandLineRunner {

        /*
         * THE DATABASE HELPERS
         * --------------------
         * Spring hands us five tools when this class is created, and we
         * store them in these fields so run() and the helpers below can use
         * them:
         * - characters: count the characters already saved, and save new ones.
         * - users: the same for logins (the app_users table).
         * - tags: find or create tag rows, so seeded items and catalog
         * entries can share the same tags (one "healing" row, not ten).
         * - catalog: save the catalog entries (the shared item database).
         * - passwords: the BCrypt encoder. Passwords are hashed with it
         * before they are saved, so the plain password never reaches the
         * database.
         */
        private final CharacterRepository characters;
        private final AppUserRepository users;
        private final TagRepository tags;
        private final CatalogItemRepository catalog;
        private final PasswordEncoder passwords;
        private final RecipeRepository recipes;

        /*
         * THE CONSTRUCTOR
         * ---------------
         * Spring calls this once at startup and passes in the five tools
         * above. We store them in the fields. There is nothing else to do here.
         */
        public SeedData(CharacterRepository characters, AppUserRepository users,
                        TagRepository tags, CatalogItemRepository catalog,
                        PasswordEncoder passwords, RecipeRepository recipes) {
                this.characters = characters;
                this.users = users;
                this.tags = tags;
                this.catalog = catalog;
                this.passwords = passwords;
                this.recipes = recipes;
        }

        /*
         * run(): SEED THE PARTY, ONCE
         * ---------------------------
         * Spring runs this method automatically when the app starts,
         * because this class implements CommandLineRunner. (@Transactional
         * means all the saves below happen as one database step.)
         * First, seed the logins (only when the app_users table is empty),
         * then the characters (only when the characters table is empty).
         * Each half checks its own table, so seeding is safe to run on
         * every start: it never duplicates anyone, and deleting one login
         * row brings just that login back with its default password on the
         * next boot, without touching the characters.
         * Each character block follows the same shape: create the
         * character, add its resources, add its items, in that order.
         */
        @Override
        @Transactional
        public void run(String... args) {
                /*
                 * THE LOGINS (SEED FIRST, ONLY IF THE TABLE IS EMPTY)
                 * ----------------------------------------------------
                 * Five rows: the DM plus one per player. The usernames must
                 * match the ownerUsername values on the characters below
                 * exactly, because the per-player rules compare the login name
                 * with that field. The passwords here are dev defaults: dm
                 * logs in with "dm", every player with "password". They are
                 * hashed with the BCrypt encoder before saving, so the plain
                 * text never reaches the database. Change them after seeding
                 * by editing the rows (see SETUP.md), not by editing this file:
                 * this block only runs while the table is empty, so edits here
                 * would not change rows that already exist.
                 */
                if (users.count() == 0) {
                        users.save(new AppUser("dm", passwords.encode("dm"), UserRole.DM));
                        users.save(new AppUser("uri", passwords.encode("dnd"), UserRole.PLAYER));
                        users.save(new AppUser("etsuko", passwords.encode("dnd"), UserRole.PLAYER));
                        users.save(new AppUser("jelly", passwords.encode("dnd"), UserRole.PLAYER));
                        users.save(new AppUser("odessa", passwords.encode("dnd"), UserRole.PLAYER));
                }

                /*
                 * THE CATALOG (SEED WHEN EMPTY, LIKE THE LOGINS)
                 * ---------------------------------------------
                 * The shared item database, seeded from the list at the bottom
                 * of this file. It has its own check, so it seeds even when
                 * the characters already exist, and never duplicates itself.
                 */
                seedCatalog();
                seedRecipes();

                if (characters.count() > 0) {
                        return; // characters already seeded, do nothing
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
                                "A sturdy steel mace. Simple, reliable, and hard to break.", new BigDecimal("5"),
                                List.of("melee", "bludgeoning"), EquipmentSlot.MAIN_HAND);
                addItem(uri, "Shield", 1, "+2 AC", ItemCategory.GEAR, ItemSubcategory.SHIELD, 6, Rarity.COMMON,
                                "A wooden shield strapped to the forearm. +2 AC while held.", new BigDecimal("10"),
                                List.of("armor", "shield"), EquipmentSlot.OFF_HAND);
                addItem(uri, "Holy Symbol", 1, "Spellcasting focus", ItemCategory.TREASURE, ItemSubcategory.NECK, 1,
                                Rarity.COMMON, "A small emblem of Uri's faith, used as a spellcasting focus.",
                                new BigDecimal("5"),
                                List.of("holy", "focus"), EquipmentSlot.NECK);
                addItem(uri, "Potion of Healing", 2, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5,
                                Rarity.COMMON,
                                "A red liquid that restores 2d4+2 hit points when drunk.", new BigDecimal("50"),
                                List.of("healing", "potion"), null);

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
                                ItemSubcategory.MAIN_HAND, 3, Rarity.UNCOMMON,
                                "A longsword etched with oni script. Sharp enough to shave with.", new BigDecimal("15"),
                                List.of("melee", "slashing"), EquipmentSlot.MAIN_HAND);
                addItem(etsuko, "Chain Mail", 1, null, ItemCategory.GEAR, ItemSubcategory.CHEST, 55, Rarity.COMMON,
                                "Interlocking metal rings. Heavy, but it turns most blades.", new BigDecimal("75"),
                                List.of("armor", "heavy"), EquipmentSlot.CHEST);
                // Example of the new subcategory rule: a helmet is GEAR + HEAD, so it fits the
                // head slot.
                // It starts unequipped (null slot), so it can be equipped from the Equipment
                // screen.
                addItem(etsuko, "Horned Helm", 1, null, ItemCategory.GEAR, ItemSubcategory.HEAD, 3, Rarity.COMMON,
                                "A horned helm, more intimidating than protective. Etsuko likes it that way.",
                                new BigDecimal("12"),
                                List.of("armor", "helmet"), null);
                addItem(etsuko, "Rope (50 ft)", 1, null, ItemCategory.GEAR, ItemSubcategory.NONE, 10, Rarity.COMMON,
                                "Fifty feet of hempen rope. Good for climbing, tying, and rescuing.",
                                new BigDecimal("1"),
                                List.of("utility"), null);
                addItem(etsuko, "Rations", 3, null, ItemCategory.FOOD, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                "A day's worth of dried food. Tastes like nothing, keeps you walking.",
                                new BigDecimal("0.5"),
                                List.of("food"), null);
                addItem(etsuko, "Potion of Healing", 1, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5,
                                Rarity.COMMON,
                                "A red liquid that restores 2d4+2 hit points when drunk.", new BigDecimal("50"),
                                List.of("healing", "potion"), null);

                /*
                 * JELLY (owner login "jelly")
                 * ---------------------------
                 * Druid / Warlock. Her Quarterstaff is WEAPON + TWO_HANDED, so
                 * it fits the main-hand slot (two-handed weapons go there for
                 * now). Her Leather Armor is GEAR + CHEST. Her herbalism kit
                 * is TOOL + NONE, so it is backpack only.
                 */
                PlayerCharacter jelly = character("Jelly", "Satyr",
                                "Circle of Roses Druid / Pact of the Old Wood Warlock",
                                6, "jelly", 44, scores(10, 14, 14, 12, 18, 16));
                addResource(jelly, "Wild Shape", 2);
                addResource(jelly, "Druid Spell Slots (3rd)", 2);
                addItem(jelly, "Quarterstaff", 1, "Oak, carved with roses", ItemCategory.WEAPON,
                                ItemSubcategory.TWO_HANDED, 4,
                                Rarity.COMMON, "An oak staff carved with roses. Doubles as a walking stick.",
                                new BigDecimal("0.2"),
                                List.of("melee", "bludgeoning"), EquipmentSlot.MAIN_HAND);
                addItem(jelly, "Leather Armor", 1, null, ItemCategory.GEAR, ItemSubcategory.CHEST, 10, Rarity.COMMON,
                                "Boiled leather armor. Light, quiet, and better than bare skin.", new BigDecimal("10"),
                                List.of("armor", "light"), EquipmentSlot.CHEST);
                addItem(jelly, "Herbalism Kit", 1, null, ItemCategory.TOOL, ItemSubcategory.NONE, 3, Rarity.COMMON,
                                "Pouches, clippers, and vials for gathering and preparing herbs.", new BigDecimal("5"),
                                List.of("tool", "herbalism"), null);
                addItem(jelly, "Potion of Healing", 1, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5,
                                Rarity.COMMON,
                                "A red liquid that restores 2d4+2 hit points when drunk.", new BigDecimal("50"),
                                List.of("healing", "potion"), null);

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
                                Rarity.UNCOMMON, "A longbow of fey-touched yew. It hums faintly when drawn.",
                                new BigDecimal("50"),
                                List.of("ranged", "bow"), EquipmentSlot.MAIN_HAND);
                addItem(odessa, "Shortsword", 1, null, ItemCategory.WEAPON, ItemSubcategory.OFF_HAND, 2, Rarity.COMMON,
                                "A short blade for close work, kept sharp and quiet.", new BigDecimal("10"),
                                List.of("melee", "piercing"), EquipmentSlot.OFF_HAND);
                addItem(odessa, "Arrows", 20, null, ItemCategory.GEAR, ItemSubcategory.NONE, 0.05, Rarity.COMMON,
                                "A quiver of twenty arrows, fletched with grey goose feathers.", new BigDecimal("1"),
                                List.of("ammunition", "ranged"), null);
                addItem(odessa, "Thieves' Tools", 1, null, ItemCategory.TOOL, ItemSubcategory.NONE, 1, Rarity.COMMON,
                                "Lockpicks, a file, and a small mirror, in a leather roll.", new BigDecimal("25"),
                                List.of("tool", "thieves"), null);
                addItem(odessa, "Potion of Healing", 2, "2d4+2", ItemCategory.POTION, ItemSubcategory.NONE, 0.5,
                                Rarity.COMMON,
                                "A red liquid that restores 2d4+2 hit points when drunk.", new BigDecimal("50"),
                                List.of("healing", "potion"), null);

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
         * weight of ONE unit in pounds, the rarity, a description (or null
         * for none), the price in gold pieces (or null for unknown), the
         * tag names as plain words (or List.of() for none), and the slot
         * it starts equipped in (or null for "backpack, not worn").
         * The description, price, and tags are the detail-sheet fields:
         * they are what you see when you tap the item in the app.
         * This helper builds items directly instead of calling the service,
         * because seeding runs before any login exists and the service
         * checks ownership. The service's tag cleanup (lowercasing and
         * reusing tag rows) does not run here, so the tag names below are
         * already lowercase. Like addResource(), this does not save
         * anything itself: the character save at the end of run() saves
         * the items too.
         */
        private void addItem(PlayerCharacter c, String name, int quantity, String notes,
                        ItemCategory category, ItemSubcategory subcategory,
                        double weight, Rarity rarity, String description,
                        BigDecimal price, List<String> tagNames,
                        EquipmentSlot slot) {
                InventoryItem i = new InventoryItem();
                i.setName(name);
                i.setQuantity(quantity);
                i.setNotes(notes);
                i.setCategory(category);
                i.setSubcategory(subcategory);
                i.setWeight(weight);
                i.setRarity(rarity);
                i.setDescription(description);
                i.setPrice(price);
                i.setCharacter(c);
                c.getItems().add(i);
                // Tags are attached by looking each name up in the tags table,
                // creating the row when it does not exist yet. Saving the
                // character at the end of run() saves the items and their links.
                for (String tagName : tagNames) {
                        Tag tag = tags.findByName(tagName)
                                        .orElseGet(() -> tags.save(new Tag(tagName)));
                        i.getTags().add(tag);
                }
        }

        /*
         * THE CATALOG: THE SHARED ITEM DATABASE
         * ------------------------------------
         * seedCatalog() fills the catalog_items table the first time the
         * app runs, and only then: if the table already has rows, it
         * returns immediately, so it never duplicates an entry. The list
         * below is the standard Player's Handbook equipment the table
         * plays with most (weapons, armor, tools, potions, scrolls, and
         * the rest), with PHB prices and one-line descriptions. Prices
         * are gold pieces; weights are pounds for one unit. The tags are
         * the same shared tag rows the inventories use, so a catalog
         * Potion of Healing and a homebrew healing draught both carry the
         * one "healing" tag.
         *
         * To add a standard item to the catalog later, add one line below
         * and restart on a fresh database, or insert the row directly.
         * Like the characters, editing this list does not change rows
         * that already exist: the catalog persists in Postgres.
         */
        private void seedCatalog() {
                if (catalog.count() > 0) {
                        return; // catalog already seeded, do nothing
                }
                // WEAPONS (one-handed unless the subcategory says TWO_HANDED).
                addCatalogItem("Dagger", ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 1, Rarity.COMMON,
                                "A small blade, easy to hide and quick to throw.", new BigDecimal("2"),
                                List.of("melee", "piercing"));
                addCatalogItem("Shortsword", ItemCategory.WEAPON, ItemSubcategory.OFF_HAND, 2, Rarity.COMMON,
                                "A short blade for close work, kept sharp and quiet.", new BigDecimal("10"),
                                List.of("melee", "piercing"));
                addCatalogItem("Longsword", ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 3, Rarity.COMMON,
                                "A versatile blade: one hand, or two for extra force.", new BigDecimal("15"),
                                List.of("melee", "slashing"));
                addCatalogItem("Greatsword", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 6, Rarity.COMMON,
                                "A massive two-handed blade that hits like a falling tree.", new BigDecimal("50"),
                                List.of("melee", "slashing", "two-handed"));
                addCatalogItem("Greataxe", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 7, Rarity.COMMON,
                                "A heavy two-handed axe, favored by barbarians.", new BigDecimal("30"),
                                List.of("melee", "slashing", "two-handed"));
                addCatalogItem("Warhammer", ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 2, Rarity.COMMON,
                                "A hammer built for breaking armor and bone.", new BigDecimal("15"),
                                List.of("melee", "bludgeoning"));
                addCatalogItem("Mace", ItemCategory.WEAPON, ItemSubcategory.MAIN_HAND, 4, Rarity.COMMON,
                                "A sturdy steel mace. Simple, reliable, and hard to break.", new BigDecimal("5"),
                                List.of("melee", "bludgeoning"));
                addCatalogItem("Quarterstaff", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 4, Rarity.COMMON,
                                "A stout wooden staff. Doubles as a walking stick.", new BigDecimal("0.2"),
                                List.of("melee", "bludgeoning"));
                addCatalogItem("Longbow", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 2, Rarity.COMMON,
                                "A tall bow with a long, flat arc. Needs arrows.", new BigDecimal("50"),
                                List.of("ranged", "bow"));
                addCatalogItem("Light Crossbow", ItemCategory.WEAPON, ItemSubcategory.TWO_HANDED, 5, Rarity.COMMON,
                                "A crossbow you load by hand. Slower than a bow, hits harder.", new BigDecimal("25"),
                                List.of("ranged", "crossbow"));
                // ARMOR (all GEAR: the armor category became GEAR, see ItemCategory).
                addCatalogItem("Leather Armor", ItemCategory.GEAR, ItemSubcategory.CHEST, 10, Rarity.COMMON,
                                "Boiled leather armor. Light, quiet, and better than bare skin.", new BigDecimal("10"),
                                List.of("armor", "light"));
                addCatalogItem("Studded Leather Armor", ItemCategory.GEAR, ItemSubcategory.CHEST, 13, Rarity.COMMON,
                                "Leather armor with metal studs. A little tougher, a little heavier.",
                                new BigDecimal("45"),
                                List.of("armor", "light"));
                addCatalogItem("Chain Shirt", ItemCategory.GEAR, ItemSubcategory.CHEST, 20, Rarity.COMMON,
                                "A shirt of interlocking metal rings, worn under a tunic.", new BigDecimal("50"),
                                List.of("armor", "medium"));
                addCatalogItem("Scale Mail", ItemCategory.GEAR, ItemSubcategory.CHEST, 45, Rarity.COMMON,
                                "Overlapping metal scales on a leather backing. Noisy, sturdy.", new BigDecimal("50"),
                                List.of("armor", "medium"));
                addCatalogItem("Breastplate", ItemCategory.GEAR, ItemSubcategory.CHEST, 20, Rarity.COMMON,
                                "A fitted metal chest plate. Good protection without the bulk.", new BigDecimal("400"),
                                List.of("armor", "medium"));
                addCatalogItem("Half Plate", ItemCategory.GEAR, ItemSubcategory.CHEST, 40, Rarity.COMMON,
                                "Metal plates over chain. Nearly full plate, half the fuss.", new BigDecimal("750"),
                                List.of("armor", "medium"));
                addCatalogItem("Chain Mail", ItemCategory.GEAR, ItemSubcategory.CHEST, 55, Rarity.COMMON,
                                "Interlocking metal rings. Heavy, but it turns most blades.", new BigDecimal("75"),
                                List.of("armor", "heavy"));
                addCatalogItem("Splint Armor", ItemCategory.GEAR, ItemSubcategory.CHEST, 60, Rarity.COMMON,
                                "Narrow metal strips riveted to leather. Heavy and loud.", new BigDecimal("200"),
                                List.of("armor", "heavy"));
                addCatalogItem("Plate Armor", ItemCategory.GEAR, ItemSubcategory.CHEST, 65, Rarity.COMMON,
                                "Full plate: shaped metal from head to toe. The best money buys.",
                                new BigDecimal("1500"),
                                List.of("armor", "heavy"));
                addCatalogItem("Shield", ItemCategory.GEAR, ItemSubcategory.SHIELD, 6, Rarity.COMMON,
                                "A wooden shield strapped to the forearm. +2 AC while held.", new BigDecimal("10"),
                                List.of("armor", "shield"));
                // OTHER GEAR.
                addCatalogItem("Backpack", ItemCategory.GEAR, ItemSubcategory.NONE, 5, Rarity.COMMON,
                                "A sturdy pack that holds everything else on this list.", new BigDecimal("2"),
                                List.of("utility"));
                addCatalogItem("Bedroll", ItemCategory.GEAR, ItemSubcategory.NONE, 7, Rarity.COMMON,
                                "A rolled blanket and mat. Better than the bare ground.", new BigDecimal("1"),
                                List.of("utility"));
                addCatalogItem("Rope (50 ft)", ItemCategory.GEAR, ItemSubcategory.NONE, 10, Rarity.COMMON,
                                "Fifty feet of hempen rope. Good for climbing, tying, and rescuing.",
                                new BigDecimal("1"),
                                List.of("utility"));
                addCatalogItem("Grappling Hook", ItemCategory.GEAR, ItemSubcategory.NONE, 4, Rarity.COMMON,
                                "A hooked iron anchor, for rope and high walls.", new BigDecimal("2"),
                                List.of("utility"));
                addCatalogItem("Crowbar", ItemCategory.GEAR, ItemSubcategory.NONE, 5, Rarity.COMMON,
                                "A steel bar for prying open doors, chests, and lids.", new BigDecimal("2"),
                                List.of("utility"));
                addCatalogItem("Tent", ItemCategory.GEAR, ItemSubcategory.NONE, 20, Rarity.COMMON,
                                "A two-person tent. Keeps the rain off, mostly.", new BigDecimal("2"),
                                List.of("utility"));
                addCatalogItem("Lantern", ItemCategory.GEAR, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                "A hooded lantern. Burns oil, lights 30 feet around you.", new BigDecimal("5"),
                                List.of("light"));
                addCatalogItem("Torch", ItemCategory.GEAR, ItemSubcategory.NONE, 1, Rarity.COMMON,
                                "A stick wrapped in oil-soaked cloth. Burns for an hour.", new BigDecimal("0.01"),
                                List.of("light"));
                addCatalogItem("Waterskin", ItemCategory.GEAR, ItemSubcategory.NONE, 5, Rarity.COMMON,
                                "A leather skin that holds a day's drinking water.", new BigDecimal("0.2"),
                                List.of("utility"));
                // TOOLS.
                addCatalogItem("Thieves' Tools", ItemCategory.TOOL, ItemSubcategory.NONE, 1, Rarity.COMMON,
                                "Lockpicks, a file, and a small mirror, in a leather roll.", new BigDecimal("25"),
                                List.of("tool", "thieves"));
                addCatalogItem("Herbalism Kit", ItemCategory.TOOL, ItemSubcategory.NONE, 3, Rarity.COMMON,
                                "Pouches, clippers, and vials for gathering and preparing herbs.", new BigDecimal("5"),
                                List.of("tool", "herbalism"));
                addCatalogItem("Healer's Kit", ItemCategory.TOOL, ItemSubcategory.NONE, 3, Rarity.COMMON,
                                "Bandages, salves, and splints. Ten uses, then it is empty.", new BigDecimal("5"),
                                List.of("tool", "healing"));
                addCatalogItem("Climber's Kit", ItemCategory.TOOL, ItemSubcategory.NONE, 12, Rarity.COMMON,
                                "Pitons, boot tips, gloves, and a harness for climbing.", new BigDecimal("25"),
                                List.of("tool", "climbing"));
                addCatalogItem("Smith's Tools", ItemCategory.TOOL, ItemSubcategory.NONE, 8, Rarity.COMMON,
                                "Hammers, tongs, and bellows for working metal.", new BigDecimal("20"),
                                List.of("tool", "smithing"));
                // POTIONS.
                addCatalogItem("Potion of Healing", ItemCategory.POTION, ItemSubcategory.NONE, 0.5, Rarity.COMMON,
                                "A red liquid that restores 2d4+2 hit points when drunk.", new BigDecimal("50"),
                                List.of("healing", "potion"));
                addCatalogItem("Potion of Greater Healing", ItemCategory.POTION, ItemSubcategory.NONE, 0.5,
                                Rarity.UNCOMMON,
                                "A stronger red liquid that restores 4d4+4 hit points when drunk.",
                                new BigDecimal("100"),
                                List.of("healing", "potion"));
                addCatalogItem("Antitoxin", ItemCategory.POTION, ItemSubcategory.NONE, 0, Rarity.COMMON,
                                "A vial that gives advantage on saving throws against poison for an hour.",
                                new BigDecimal("50"),
                                List.of("potion", "antidote"));
                // SCROLLS.
                addCatalogItem("Scroll of Fireball", ItemCategory.SCROLL, ItemSubcategory.NONE, 0, Rarity.RARE,
                                "A scroll holding the fireball spell. Read it to cast fireball once.",
                                new BigDecimal("250"),
                                List.of("scroll", "spell"));
                addCatalogItem("Scroll of Cure Wounds", ItemCategory.SCROLL, ItemSubcategory.NONE, 0, Rarity.UNCOMMON,
                                "A scroll holding the cure wounds spell. Read it to cast it once.",
                                new BigDecimal("100"),
                                List.of("scroll", "spell", "healing"));
                // TREASURE (foci).
                addCatalogItem("Holy Symbol", ItemCategory.TREASURE, ItemSubcategory.NECK, 1, Rarity.COMMON,
                                "A small emblem of faith, used as a spellcasting focus.", new BigDecimal("5"),
                                List.of("holy", "focus"));
                addCatalogItem("Arcane Focus Crystal", ItemCategory.TREASURE, ItemSubcategory.NONE, 1, Rarity.COMMON,
                                "A crystal that channels arcane magic as a spellcasting focus.", new BigDecimal("10"),
                                List.of("arcane", "focus"));
                addCatalogItem("Component Pouch", ItemCategory.TREASURE, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                "A pouch of the small components most spells need.", new BigDecimal("25"),
                                List.of("arcane", "focus"));
                // FOOD, KEYS, INGREDIENTS, COMPONENTS.
                addCatalogItem("Rations", ItemCategory.FOOD, ItemSubcategory.NONE, 2, Rarity.COMMON,
                                "A day's worth of dried food. Tastes like nothing, keeps you walking.",
                                new BigDecimal("0.5"),
                                List.of("food"));
                addCatalogItem("Iron Key", ItemCategory.KEY, ItemSubcategory.NONE, 0, Rarity.COMMON,
                                "An ordinary iron key. Nobody remembers what it opens.", new BigDecimal("1"),
                                List.of("key"));
                addCatalogItem("Mandrake Root", ItemCategory.INGREDIENT, ItemSubcategory.NONE, 0.1, Rarity.COMMON,
                                "A knotted root, useful in herbalism and old folk remedies.", new BigDecimal("10"),
                                List.of("ingredient", "herbalism"));
                addCatalogItem("Diamond Dust", ItemCategory.COMPONENT, ItemSubcategory.NONE, 0, Rarity.UNCOMMON,
                                "A pouch of diamond dust, worth 100 gold. Spells eat it.", new BigDecimal("100"),
                                List.of("component", "spell"));
        }

        /*
         * SEED THE RECIPES (ONLY WHEN THE TABLE IS EMPTY)
         * ---------------------------------------------
         * Two example recipes, both needing a Herbalism Kit: a free
         * Potion of Healing from 2 Mandrake Root, and an antitoxin from
         * 1 Mandrake Root for 25 gold. They run on first boot even when
         * the characters already exist, because they check their own
         * table, so your current database gets them on the next start.
         * Jelly already owns a Herbalism Kit in the seed data, so she
         * sees both as soon as the backend starts with V7.
         */
        private void seedRecipes() {
                if (recipes.count() > 0) {
                        return; // recipes already seeded, do nothing
                }
                addRecipe("Brew Potion of Healing", "Herbalism Kit", "Potion of Healing", 1, null,
                                List.of(new RecipeIngredient("Mandrake Root", 2)));
                addRecipe("Brew Antitoxin", "Herbalism Kit", "Antitoxin", 1, 25,
                                List.of(new RecipeIngredient("Mandrake Root", 1)));
        }

        /*
         * HELPER: addRecipe()
         * -------------------
         * Save one recipe. The arguments, in order, are: the recipe name,
         * the tool it needs, the catalog item it yields (by name), how
         * many one craft makes, the gold cost (or null for free), and the
         * ingredient list. The output is looked up in the catalog by its
         * exact name, so it must already exist there.
         */
        private void addRecipe(String name, String toolName, String outputName,
                        int outputQuantity, Integer goldCost,
                        List<RecipeIngredient> ingredients) {
                CatalogItem output = catalog.findByNameContainingIgnoreCaseOrderByNameAsc(
                                outputName, PageRequest.of(0, 1)).stream()
                                .filter(e -> e.getName().equals(outputName)).findFirst()
                                .orElseThrow(() -> new IllegalStateException("catalog item not found: " + outputName));
                Recipe recipe = new Recipe();
                recipe.setName(name);
                recipe.setToolName(toolName);
                recipe.setOutput(output);
                recipe.setOutputQuantity(outputQuantity);
                recipe.setGoldCost(goldCost);
                for (RecipeIngredient ing : ingredients) {
                        ing.setRecipe(recipe);
                        recipe.getIngredients().add(ing);
                }
                recipes.save(recipe);
        }

        /*
         * HELPER: addCatalogItem()
         * ------------------------
         * Save one catalog entry. The arguments, in order, are: the name,
         * the category, the subcategory, the weight of ONE unit in pounds,
         * the rarity, a description, the price in gold pieces, and the tag
         * names as plain words. The tag names below are already lowercase,
         * matching the rule that tags are stored lowercase. Like the item
         * helper above, it looks each tag up in the tags table and creates
         * the row when it does not exist yet, so the catalog and the
         * inventories share the same tag rows.
         */
        private void addCatalogItem(String name, ItemCategory category, ItemSubcategory subcategory,
                        double weight, Rarity rarity, String description,
                        BigDecimal price, List<String> tagNames) {
                CatalogItem entry = new CatalogItem(name, category, subcategory, weight, rarity, description, price);
                for (String tagName : tagNames) {
                        Tag tag = tags.findByName(tagName)
                                        .orElseGet(() -> tags.save(new Tag(tagName)));
                        entry.getTags().add(tag);
                }
                catalog.save(entry);
        }
}
