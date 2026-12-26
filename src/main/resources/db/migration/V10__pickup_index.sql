CREATE INDEX restaurant_pickup_geography ON actors
    USING gist ((ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography))
    WHERE role = 'RESTAURANT';
