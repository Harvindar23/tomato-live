ALTER TABLE actors ADD COLUMN realm TEXT NOT NULL DEFAULT 'EVAL'
    CHECK (realm IN ('EVAL', 'DEMO', 'WORKSPACE'));

CREATE TABLE account_credentials (
    actor_id UUID PRIMARY KEY REFERENCES actors(id),
    username VARCHAR(64) NOT NULL UNIQUE,
    display_name VARCHAR(100) NOT NULL,
    password_hash TEXT NOT NULL
);

CREATE INDEX orders_customer_recent ON orders (customer_id, created_at DESC);
CREATE INDEX orders_restaurant_recent ON orders (restaurant_id, created_at DESC);
CREATE INDEX orders_rider_recent ON orders (rider_id, created_at DESC) WHERE rider_id IS NOT NULL;

ALTER TABLE payment_events ADD COLUMN source TEXT NOT NULL DEFAULT 'EVAL'
    CHECK (source IN ('EVAL', 'WORKSPACE_MOCK'));
ALTER TABLE payment_events DROP CONSTRAINT payment_events_pkey;
ALTER TABLE payment_events ADD PRIMARY KEY (source, id);
