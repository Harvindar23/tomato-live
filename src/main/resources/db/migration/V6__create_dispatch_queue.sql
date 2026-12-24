ALTER TABLE actors ADD COLUMN used_slots INTEGER NOT NULL DEFAULT 0;

UPDATE actors a SET used_slots = (
    SELECT COUNT(*) FROM orders o WHERE o.rider_id = a.id AND o.status IN ('READY', 'PICKED_UP')
) WHERE a.role = 'RIDER';

ALTER TABLE actors ADD CHECK (used_slots >= 0 AND used_slots <= COALESCE(capacity, 0));

CREATE TABLE dispatch_jobs (
    order_id UUID PRIMARY KEY REFERENCES orders(id),
    due_at TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    round INTEGER NOT NULL DEFAULT 1
);

CREATE INDEX dispatch_jobs_due ON dispatch_jobs (due_at, order_id);

CREATE TABLE rider_offers (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders(id),
    rider_id UUID NOT NULL REFERENCES actors(id),
    dispatch_round INTEGER NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'EXPIRED', 'CANCELLED')),
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX rider_offers_one_live_per_order ON rider_offers (order_id)
    WHERE status IN ('PENDING', 'ACCEPTED');

CREATE INDEX rider_offers_rider_pending ON rider_offers (rider_id, expires_at) WHERE status = 'PENDING';
CREATE INDEX rider_offers_order_round ON rider_offers (order_id, dispatch_round);

INSERT INTO dispatch_jobs (order_id)
SELECT id FROM orders WHERE status = 'READY' AND rider_id IS NULL;
