-- ===========================================================================
-- V4: WEAPON SETS (DIABLO-STYLE, TWO SETS, MAIN HAND + OFF HAND ONLY)
-- ===========================================================================
-- WHAT THIS FILE DOES, IN PLAIN ENGLISH
-- --------------------------------------
-- Flyway runs this file once, on the next boot after V3 has run, and
-- records that it ran, so it never runs again. It adds weapon sets:
-- every character gets TWO weapon sets (Set I and Set II), each holding
-- one main-hand weapon and one off-hand weapon (or shield). Only the
-- two hand slots have sets. Armor, rings, and everything else is
-- shared: a helmet is the same helmet whichever set is active.
--
-- THE TWO NEW COLUMNS
-- -------------------
-- 1. inventory_items.equipped_set: which weapon set an equipped weapon
--    belongs to, 1 or 2. Only weapons in MAIN_HAND or OFF_HAND ever
--    have a number here. Armor stays empty (NULL), because armor has
--    no sets, and backpack items stay empty too, because they are not
--    equipped at all. The backfill below gives every weapon that is
--    already equipped Set I, so nothing anyone owns disappears or
--    moves when this migration runs.
-- 2. characters.active_weapon_set: which set this character is
--    currently using, 1 or 2. New characters start on Set I. The
--    Equipment screen flips this number when you tap Set I / Set II;
--    flipping it never moves an item, it only changes which set the
--    paper doll shows.
-- ===========================================================================

ALTER TABLE inventory_items ADD COLUMN equipped_set INTEGER;

ALTER TABLE characters ADD COLUMN active_weapon_set INTEGER NOT NULL DEFAULT 1;

-- Every weapon already equipped lands in Set I. Armor is untouched:
-- its equipped_set stays NULL, which means "no set, shared".
UPDATE inventory_items SET equipped_set = 1 WHERE equipped_slot IN ('MAIN_HAND', 'OFF_HAND');
