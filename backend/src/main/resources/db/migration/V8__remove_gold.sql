-- V7 added gold to crafting: a gold cost on recipes and a gold
-- balance on characters. The table handles gold in person now, so
-- the app no longer tracks it: this migration drops both columns.
-- (Dropping a column is permanent, but every gold balance was 0:
-- gold was only ever spent by crafting, and crafting just shipped.)
ALTER TABLE recipes DROP COLUMN gold_cost;
ALTER TABLE characters DROP COLUMN gold;
