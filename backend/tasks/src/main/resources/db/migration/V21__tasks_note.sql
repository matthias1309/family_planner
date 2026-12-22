-- TASK phase 6: optional one-off note on an assigned card (REQ-TASK-029); belongs to the card, not to the catalog task.
ALTER TABLE task_cards ADD COLUMN note TEXT;
