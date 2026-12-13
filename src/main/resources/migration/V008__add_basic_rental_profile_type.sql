ALTER TABLE rent_manager.rental_profiles
    MODIFY COLUMN type ENUM (
        'INVALID',
        'INDIVIDUAL',
        'BASIC',
        'BUSINESS',
        'ENTERPRISE'
    ) NOT NULL;
