-- V5: split the item description into flavor text and in-game effects.
-- ----------------------------------------------------------------------
-- An item used to have one "description" column holding everything:
-- the story (flavor) and the rules (what it does in the game) all
-- mixed into one wall of text. Now there are two columns:
--   - description: the flavor text, what the item is and looks like.
--     This column already exists, so nothing is copied or moved: the
--     text that is already there simply becomes the flavor text.
--   - effect_text: the in-game effects (the rules), for example
--     "Restores 2d4+2 hit points when drunk." It starts empty (NULL)
--     for every item, and is filled in later through the app's
--     homebrew form or by editing the table directly.
-- Both tables get the column: inventory_items (what a character owns)
-- and catalog_items (the shared templates the catalog search copies
-- from). The frontend shows the two as separate sections on the
-- detail sheet, and only shows the Effects section when the item
-- actually has effect text.
ALTER TABLE inventory_items ADD COLUMN effect_text TEXT;
ALTER TABLE catalog_items ADD COLUMN effect_text TEXT;
