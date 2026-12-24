CREATE TABLE actors (
    id UUID PRIMARY KEY,
    role TEXT NOT NULL CHECK (role IN ('CUSTOMER', 'RESTAURANT', 'RIDER', 'ADMIN')),
    capacity INTEGER,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CHECK (latitude BETWEEN -90 AND 90),
    CHECK (longitude BETWEEN -180 AND 180),
    CHECK ((role = 'RIDER' AND capacity IS NOT NULL AND capacity > 0)
        OR (role <> 'RIDER' AND capacity IS NULL))
);
