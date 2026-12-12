ALTER TABLE rent_manager.viewing_bookings
    MODIFY COLUMN payment_status ENUM (
        'AWAITING_AGENT_CONFIRMATION',
        'AWAITING_PAYMENT',
        'FAILED',
        'NOT_REQUIRED',
        'PAID',
        'REFUNDED'
    ) NOT NULL;
