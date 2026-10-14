-- L3: one-time gate pass for a trial booking.
ALTER TABLE moov_pass_keys ADD COLUMN trial_booking_id INTEGER REFERENCES trial_bookings(id) ON DELETE SET NULL;

CREATE UNIQUE INDEX uq_moov_pass_keys_trial_booking
    ON moov_pass_keys(trial_booking_id)
    WHERE trial_booking_id IS NOT NULL;

ALTER TABLE moov_pass_keys DROP CONSTRAINT moov_pass_keys_source_check;
ALTER TABLE moov_pass_keys ADD CONSTRAINT moov_pass_keys_source_check
    CHECK (source IN ('STANDALONE_PURCHASE', 'BUNDLED_REGISTRATION', 'TRIAL_BOOKING'));
