CREATE TABLE menu_items (
    restaurant_id UUID NOT NULL REFERENCES actors(id),
    id TEXT NOT NULL,
    name VARCHAR(80) NOT NULL,
    price INTEGER NOT NULL CHECK (price BETWEEN 1 AND 100000),
    available BOOLEAN NOT NULL DEFAULT true,
    PRIMARY KEY (restaurant_id, id)
);

CREATE UNIQUE INDEX menu_distinct_names ON menu_items (restaurant_id, lower(name));
ALTER TABLE orders ADD COLUMN cart_key TEXT;
