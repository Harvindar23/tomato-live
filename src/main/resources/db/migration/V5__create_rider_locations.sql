CREATE TABLE rider_locations (
    rider_id UUID PRIMARY KEY REFERENCES actors(id),
    position GEOGRAPHY(POINT, 4326) NOT NULL,
    last_seen_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX rider_locations_position_gist ON rider_locations USING GIST (position);
