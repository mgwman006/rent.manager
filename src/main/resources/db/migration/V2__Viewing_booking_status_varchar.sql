-- Apply manually to existing databases.
ALTER TABLE viewing_bookings
  MODIFY COLUMN status VARCHAR(24) NOT NULL;
