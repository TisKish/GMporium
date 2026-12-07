-- V6: track charges on items (wands, staves, and the like).
-- ---------------------------------------------------------
-- Some items hold a limited number of uses: a wand with 7 charges
-- is spent down one at a time and refilled later, while its quantity
-- (how many wands) never changes. Two new columns hold that:
--   - max_charges: how many charges the item holds when full. NULL
--     means "this item has no charges at all" (a sword, a rope), so
--     most items simply leave it empty.
--   - current_charges: how many are left right now. NULL alongside a
--     NULL max; otherwise a number from 0 up to max_charges.
-- inventory_items gets both columns (what a character owns).
-- catalog_items gets only max_charges: a catalog entry is a template,
-- so it knows how many charges its copies start with, but "left" only
-- makes sense on a copy once it is in a backpack. A catalog add copies
-- the max and starts the copy full.
ALTER TABLE inventory_items ADD COLUMN max_charges INTEGER;
ALTER TABLE inventory_items ADD COLUMN current_charges INTEGER;
ALTER TABLE catalog_items ADD COLUMN max_charges INTEGER;
