-- V9: attunement. A character may be attuned to at most 3 items.
-- Each attuned item records WHICH of the three attunement slots it
-- occupies (1, 2, or 3); an item that is not attuned leaves this
-- empty (null). The number 3 itself is a rule in the service, not
-- in the database: the service refuses a fourth attunement and
-- picks the first free slot. Attunement is independent of
-- equipping: an attuned item may sit in the backpack or be worn.
ALTER TABLE inventory_items ADD COLUMN attuned_slot INTEGER;
