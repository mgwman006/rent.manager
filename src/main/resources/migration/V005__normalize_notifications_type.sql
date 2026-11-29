-- NotificationType is persisted by @Enumerated(EnumType.STRING).
-- Use VARCHAR instead of MySQL ENUM so enum values cannot truncate on schema drift.
ALTER TABLE rent_manager.notifications
    MODIFY COLUMN type VARCHAR(20) NOT NULL;