-- Staff.role is the business role placed in JWT staffRole, while user_roles is
-- the authority used by Spring Security. Older staff edits updated only staffs,
-- causing the UI to show the new module while the API returned 403.

DELETE FROM user_roles ur
USING staffs s
WHERE s.user_id = ur.user_id
  AND s.role IS NOT NULL
  AND ur.roles IN ('RECEPTION', 'ACADEMIC', 'SALES', 'ACCOUNTANT', 'HR', 'GATE_SCANNER')
  AND ur.roles <> s.role::text;

INSERT INTO user_roles (user_id, roles)
SELECT DISTINCT s.user_id, s.role::text
FROM staffs s
WHERE s.user_id IS NOT NULL
  AND s.role IS NOT NULL
  AND NOT EXISTS (
      SELECT 1
      FROM user_roles ur
      WHERE ur.user_id = s.user_id
        AND ur.roles = s.role::text
  );
