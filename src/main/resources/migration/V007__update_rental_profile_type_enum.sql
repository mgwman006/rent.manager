ALTER TABLE rent_manager.rental_profiles
    MODIFY COLUMN type ENUM (
        'INVALID',
        'INDIVIDUAL',
        'BUSINESS',
        'ENTERPRISE'
    ) NOT NULL;
