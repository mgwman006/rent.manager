ALTER TABLE rent_manager.rental_profiles
    ADD CONSTRAINT uk_rental_profiles_user_account_id UNIQUE (user_account_id),
    ADD CONSTRAINT uk_rental_profiles_phone_number UNIQUE (phone_number);
