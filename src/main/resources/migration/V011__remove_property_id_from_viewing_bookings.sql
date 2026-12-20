ALTER TABLE rent_manager.viewing_bookings
    DROP INDEX idx_viewing_bookings_property,
    DROP COLUMN property_id;
