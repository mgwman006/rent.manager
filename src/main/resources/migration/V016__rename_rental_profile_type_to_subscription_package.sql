ALTER TABLE rent_manager.rental_profiles
    CHANGE COLUMN `type` subscription_package VARCHAR(50) NOT NULL;
