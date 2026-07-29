-- ──────────────────────────────────────────────────────────────────────────
-- Fix: findByToken (unique) crash NonUniqueResultException — device_tokens
-- co du lieu trung token (ux_device_tokens_token khong loai duoc do da ton
-- tai dup truoc do). Don dup (giu ban ghi id lon nhat = moi nhat), roi dam
-- bao lai unique index (index co the da bi thieu/hong tren prod).
-- ──────────────────────────────────────────────────────────────────────────

DELETE FROM device_tokens t
    USING device_tokens t2
WHERE t.token = t2.token
  AND t.id < t2.id;

DROP INDEX IF EXISTS ux_device_tokens_token;
CREATE UNIQUE INDEX ux_device_tokens_token ON device_tokens (token);
