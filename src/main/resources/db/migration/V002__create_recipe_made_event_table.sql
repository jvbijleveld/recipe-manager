-- CREATE TABLE RECIPE_MADE_EVENT --
CREATE TABLE recipe_schema.recipe_made_event (
    id serial primary key,
    recipe bigint not null,
    email varchar(128) not null,
    made_at timestamp not null
);
ALTER TABLE recipe_schema.recipe_made_event ADD CONSTRAINT recipe_made_event_recipe_fk1 FOREIGN KEY (recipe) REFERENCES recipe_schema.recipe (id);
CREATE INDEX recipe_made_event_recipe_idx ON recipe_schema.recipe_made_event(recipe);
