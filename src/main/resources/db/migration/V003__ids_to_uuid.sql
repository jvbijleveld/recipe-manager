-- Convert all serial/bigint keys to uuid. Existing rows get a new random id and keep their
-- relations. The old numeric ids are dropped, so this cannot be undone without a backup.
-- Flyway runs this in one transaction: it either succeeds completely or changes nothing.
SET LOCAL search_path TO recipe_schema, public;

-- 1. New ids
ALTER TABLE recipe ADD COLUMN new_id uuid NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE instruction ADD COLUMN new_id uuid NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE ingredient ADD COLUMN new_id uuid NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE recipe_made_event ADD COLUMN new_id uuid NOT NULL DEFAULT gen_random_uuid();

-- 2. New references, looked up through the old ids
ALTER TABLE instruction ADD COLUMN new_recipe uuid;
UPDATE instruction i SET new_recipe = r.new_id FROM recipe r WHERE r.id = i.recipe;

ALTER TABLE ingredient ADD COLUMN new_instruction uuid;
UPDATE ingredient g SET new_instruction = i.new_id FROM instruction i WHERE i.id = g.instruction;

ALTER TABLE recipe_made_event ADD COLUMN new_recipe uuid;
UPDATE recipe_made_event e SET new_recipe = r.new_id FROM recipe r WHERE r.id = e.recipe;

-- 3. Drop the old references (including their foreign keys and indexes), then the old ids
ALTER TABLE instruction DROP COLUMN recipe;
ALTER TABLE ingredient DROP COLUMN instruction;
ALTER TABLE recipe_made_event DROP COLUMN recipe;

ALTER TABLE recipe DROP COLUMN id;
ALTER TABLE instruction DROP COLUMN id;
ALTER TABLE ingredient DROP COLUMN id;
ALTER TABLE recipe_made_event DROP COLUMN id;

-- 4. Put the new columns in place under the original names
ALTER TABLE recipe RENAME COLUMN new_id TO id;
ALTER TABLE instruction RENAME COLUMN new_id TO id;
ALTER TABLE ingredient RENAME COLUMN new_id TO id;
ALTER TABLE recipe_made_event RENAME COLUMN new_id TO id;

ALTER TABLE instruction RENAME COLUMN new_recipe TO recipe;
ALTER TABLE ingredient RENAME COLUMN new_instruction TO instruction;
ALTER TABLE recipe_made_event RENAME COLUMN new_recipe TO recipe;

ALTER TABLE instruction ALTER COLUMN recipe SET NOT NULL;
ALTER TABLE ingredient ALTER COLUMN instruction SET NOT NULL;
ALTER TABLE recipe_made_event ALTER COLUMN recipe SET NOT NULL;

ALTER TABLE recipe ADD PRIMARY KEY (id);
ALTER TABLE instruction ADD PRIMARY KEY (id);
ALTER TABLE ingredient ADD PRIMARY KEY (id);
ALTER TABLE recipe_made_event ADD PRIMARY KEY (id);

ALTER TABLE instruction ADD CONSTRAINT instruction_recipe_fk1 FOREIGN KEY (recipe) REFERENCES recipe (id);
ALTER TABLE ingredient ADD CONSTRAINT ingredient_instruction_fk1 FOREIGN KEY (instruction) REFERENCES instruction (id);
ALTER TABLE recipe_made_event ADD CONSTRAINT recipe_made_event_recipe_fk1 FOREIGN KEY (recipe) REFERENCES recipe (id);

CREATE INDEX instruction_recipe_idx ON instruction (recipe);
CREATE INDEX ingredient_instruction_idx ON ingredient (instruction);
CREATE INDEX recipe_made_event_recipe_idx ON recipe_made_event (recipe);
