-- Apply once to databases with the existing service_fee column.
-- Renaming preserves the original viewing fees; unsettled rows have no settlement amount or date.
ALTER TABLE rent_manager.viewing_bookings
    CHANGE COLUMN service_fee fee DECIMAL(38, 2) NOT NULL,
    ADD COLUMN settlement_fee DECIMAL(38, 2) DEFAULT NULL,
    ADD COLUMN settled_at DATETIME(6) DEFAULT NULL;
