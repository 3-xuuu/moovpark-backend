-- Executive Dashboard A.1: restore the legacy student's home branch.
--
-- Priority is intentional:
--   1. latest active class enrollment (strongest evidence of the current branch),
--   2. latest registration request with a branch (fallback for students not yet
--      present in student_classes).
-- Existing non-null assignments are never overwritten. DISTINCT ON plus explicit
-- tie-breakers makes this migration deterministic and idempotent.
WITH latest_active_class AS (
    SELECT DISTINCT ON (sc.student_id)
           sc.student_id,
           c.partner_id AS branch_id
    FROM student_classes sc
    JOIN classes c ON c.id = sc.class_id
    WHERE COALESCE(sc.is_withdrawn, false) = false
      AND c.partner_id IS NOT NULL
    ORDER BY sc.student_id,
             sc.registration_date DESC NULLS LAST,
             sc.class_id DESC
),
latest_registration AS (
    SELECT DISTINCT ON (r.student_id)
           r.student_id,
           r.partner_id AS branch_id
    FROM registration_requests r
    WHERE r.partner_id IS NOT NULL
    ORDER BY r.student_id,
             r.confirmed_at DESC NULLS LAST,
             r.requested_at DESC NULLS LAST,
             r.created_at DESC NULLS LAST,
             r.id DESC
),
resolved AS (
    SELECT s.id AS student_id,
           COALESCE(ac.branch_id, rr.branch_id) AS branch_id
    FROM students s
    LEFT JOIN latest_active_class ac ON ac.student_id = s.id
    LEFT JOIN latest_registration rr ON rr.student_id = s.id
    WHERE s.branch_id IS NULL
)
UPDATE students s
SET branch_id = resolved.branch_id,
    updated_at = CURRENT_TIMESTAMP
FROM resolved
WHERE s.id = resolved.student_id
  AND resolved.branch_id IS NOT NULL;
