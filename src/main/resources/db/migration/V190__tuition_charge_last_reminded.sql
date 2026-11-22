-- TC-E-04: remember when a charge was last reminded so the same charge is not delivered twice inside the cooldown.
ALTER TABLE tuition_charges ADD COLUMN last_reminded_at TIMESTAMP;
