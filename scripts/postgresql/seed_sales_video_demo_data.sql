-- =============================================================================
-- MoovPark - SALES video demo leads only (Singapore)
-- PostgreSQL 14+
--
-- This script DOES NOT create users, staffs, partners, students, classes, guest
-- orders, event registrations, KPI targets, chats or templates.
-- It only creates unassigned lead demo data in an existing tenant pool.
--
-- Before running, set v_partner_id below to your demo tenant id.
-- Safe to rerun on a demo/staging database: demo leads are matched by phone.
-- =============================================================================

BEGIN;

DO '
DECLARE
    -- CHANGE THIS to your existing demo tenant id.
    v_partner_id           integer := 4;

    v_missing_columns      text;
    v_now                  timestamp := CURRENT_TIMESTAMP::timestamp;
    v_lead_claim_id        integer;
    v_lead_overdue_id      integer;
    v_lead_stale_id        integer;
    v_lead_trial_id        integer;
    v_lead_won_id          integer;
    v_lead_lost_id         integer;
BEGIN
    -- -------------------------------------------------------------------------
    -- 0. Fail fast when the lead schema is not current.
    -- -------------------------------------------------------------------------
    SELECT string_agg(req.table_name || ''.'' || req.column_name, '', '' ORDER BY req.table_name, req.column_name)
      INTO v_missing_columns
      FROM (VALUES
          (''partners'', ''id''), (''partners'', ''name''),
          (''leads'', ''id''), (''leads'', ''partner_id''), (''leads'', ''source_partner_id''),
          (''leads'', ''assigned_partner_id''), (''leads'', ''assigned_staff_id''),
          (''leads'', ''parent_name''), (''leads'', ''parent_phone''), (''leads'', ''parent_email''),
          (''leads'', ''child_name''), (''leads'', ''source''), (''leads'', ''stage''),
          (''leads'', ''expected_value''), (''leads'', ''note''), (''leads'', ''interests''),
          (''leads'', ''preferred_visit_date''), (''leads'', ''converted_student_id''),
          (''leads'', ''next_follow_up_at''), (''leads'', ''last_activity_at''),
          (''leads'', ''created_at''), (''leads'', ''updated_at''),
          (''lead_stage_events'', ''id''), (''lead_stage_events'', ''lead_id''),
          (''lead_stage_events'', ''from_stage''), (''lead_stage_events'', ''to_stage''),
          (''lead_stage_events'', ''actor_staff_id''), (''lead_stage_events'', ''created_at''),
          (''lead_activities'', ''id''), (''lead_activities'', ''lead_id''),
          (''lead_activities'', ''actor_staff_id''), (''lead_activities'', ''type''),
          (''lead_activities'', ''outcome''), (''lead_activities'', ''content''),
          (''lead_activities'', ''duration_seconds''), (''lead_activities'', ''occurred_at''),
          (''lead_activities'', ''created_at'')
      ) AS req(table_name, column_name)
     WHERE NOT EXISTS (
         SELECT 1
           FROM information_schema.columns c
          WHERE c.table_schema = current_schema()
            AND c.table_name = req.table_name
            AND c.column_name = req.column_name
     );

    IF v_missing_columns IS NOT NULL THEN
        RAISE EXCEPTION ''SALES lead demo seed stopped. Missing schema columns: %'', v_missing_columns;
    END IF;

    -- -------------------------------------------------------------------------
    -- 1. Resolve existing tenant. Nothing is created here.
    -- -------------------------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM partners WHERE id = v_partner_id) THEN
        RAISE EXCEPTION ''Partner id % was not found. Set v_partner_id to your existing demo tenant id.'', v_partner_id;
    END IF;

    -- -------------------------------------------------------------------------
    -- 2. Demo leads. All are unassigned so your existing SALES demo account can Claim.
    -- -------------------------------------------------------------------------
    SELECT id INTO v_lead_claim_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101001''
     ORDER BY id LIMIT 1;

    IF v_lead_claim_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO CLAIM SG] Sarah Lim'', ''+6591101001'', ''claim.sg.demo@moovpark.local'',
            ''Ethan Lim'', ''WEB_FORM'', ''NEW'', 850,
            ''[DEMO SALES SG] New unassigned lead. Use Claim during recording.'',
            ''Weekend robotics'', ''Saturday afternoon'',
            NULL, NULL, NULL, v_now - INTERVAL ''20 minutes'', v_now - INTERVAL ''20 minutes''
        ) RETURNING id INTO v_lead_claim_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO CLAIM SG] Sarah Lim'',
            parent_email = ''claim.sg.demo@moovpark.local'', child_name = ''Ethan Lim'', source = ''WEB_FORM'',
            stage = ''NEW'', expected_value = 850,
            note = ''[DEMO SALES SG] New unassigned lead. Use Claim during recording.'',
            interests = ''Weekend robotics'', preferred_visit_date = ''Saturday afternoon'',
            converted_student_id = NULL, next_follow_up_at = NULL, last_activity_at = NULL, updated_at = v_now
        WHERE id = v_lead_claim_id;
    END IF;

    SELECT id INTO v_lead_overdue_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101002''
     ORDER BY id LIMIT 1;

    IF v_lead_overdue_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO OVERDUE SG] Jonathan Ng'', ''+6591101002'', ''overdue.sg.demo@moovpark.local'',
            ''Lucas Ng'', ''HOTLINE'', ''CONTACTED'', 920,
            ''[DEMO SALES SG] Claim this lead first, then it appears as overdue follow-up.'',
            ''Robotics trial class'', ''Weekday evening'',
            NULL, v_now - INTERVAL ''2 hours'', v_now - INTERVAL ''2 days'',
            v_now - INTERVAL ''3 days'', v_now - INTERVAL ''2 days''
        ) RETURNING id INTO v_lead_overdue_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO OVERDUE SG] Jonathan Ng'',
            parent_email = ''overdue.sg.demo@moovpark.local'', child_name = ''Lucas Ng'', source = ''HOTLINE'',
            stage = ''CONTACTED'', expected_value = 920,
            note = ''[DEMO SALES SG] Claim this lead first, then it appears as overdue follow-up.'',
            interests = ''Robotics trial class'', preferred_visit_date = ''Weekday evening'',
            converted_student_id = NULL, next_follow_up_at = v_now - INTERVAL ''2 hours'',
            last_activity_at = v_now - INTERVAL ''2 days'', updated_at = v_now
        WHERE id = v_lead_overdue_id;
    END IF;

    SELECT id INTO v_lead_stale_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101003''
     ORDER BY id LIMIT 1;

    IF v_lead_stale_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO STALE SG] Karen Teo'', ''+6591101003'', ''stale.sg.demo@moovpark.local'',
            ''Ava Teo'', ''FANPAGE'', ''CONSULTED'', 780,
            ''[DEMO SALES SG] Claim this lead first to demo stale/no follow-up.'',
            ''Basic STEAM'', NULL,
            NULL, NULL, v_now - INTERVAL ''10 days'',
            v_now - INTERVAL ''15 days'', v_now - INTERVAL ''10 days''
        ) RETURNING id INTO v_lead_stale_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO STALE SG] Karen Teo'',
            parent_email = ''stale.sg.demo@moovpark.local'', child_name = ''Ava Teo'', source = ''FANPAGE'',
            stage = ''CONSULTED'', expected_value = 780,
            note = ''[DEMO SALES SG] Claim this lead first to demo stale/no follow-up.'',
            interests = ''Basic STEAM'', preferred_visit_date = NULL,
            converted_student_id = NULL, next_follow_up_at = NULL,
            last_activity_at = v_now - INTERVAL ''10 days'', updated_at = v_now
        WHERE id = v_lead_stale_id;
    END IF;

    SELECT id INTO v_lead_trial_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101004''
     ORDER BY id LIMIT 1;

    IF v_lead_trial_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO CONVERT SG] Grace Wong'', ''+6591101004'', ''parent.won.sg.demo@moovpark.local'',
            ''Noah Wong'', ''WALK_IN'', ''TRIAL'', 1050,
            ''[DEMO SALES SG] Claim this lead before converting WON.'',
            ''Robotics Explorer'', ''Trial completed'',
            NULL, NULL, v_now - INTERVAL ''1 day'',
            v_now - INTERVAL ''6 days'', v_now - INTERVAL ''1 day''
        ) RETURNING id INTO v_lead_trial_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO CONVERT SG] Grace Wong'',
            parent_email = ''parent.won.sg.demo@moovpark.local'', child_name = ''Noah Wong'', source = ''WALK_IN'',
            stage = ''TRIAL'', expected_value = 1050,
            note = ''[DEMO SALES SG] Claim this lead before converting WON.'',
            interests = ''Robotics Explorer'', preferred_visit_date = ''Trial completed'',
            converted_student_id = NULL, next_follow_up_at = NULL,
            last_activity_at = v_now - INTERVAL ''1 day'', updated_at = v_now
        WHERE id = v_lead_trial_id;
    END IF;

    SELECT id INTO v_lead_won_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101005''
     ORDER BY id LIMIT 1;

    IF v_lead_won_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO KPI WON SG] Rachel Koh'', ''+6591101005'', ''kpi.won.sg.demo@moovpark.local'',
            ''Chloe Koh'', ''MANUAL'', ''WON'', 950,
            ''[DEMO SALES SG] Closed sample lead. Claim not needed for recording.'',
            ''Robotics Explorer'', NULL,
            NULL, NULL, v_now - INTERVAL ''4 days'',
            v_now - INTERVAL ''12 days'', v_now - INTERVAL ''4 days''
        ) RETURNING id INTO v_lead_won_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO KPI WON SG] Rachel Koh'',
            parent_email = ''kpi.won.sg.demo@moovpark.local'', child_name = ''Chloe Koh'', source = ''MANUAL'',
            stage = ''WON'', expected_value = 950,
            note = ''[DEMO SALES SG] Closed sample lead. Claim not needed for recording.'',
            interests = ''Robotics Explorer'', preferred_visit_date = NULL,
            next_follow_up_at = NULL, last_activity_at = v_now - INTERVAL ''4 days'', updated_at = v_now
        WHERE id = v_lead_won_id;
    END IF;

    SELECT id INTO v_lead_lost_id FROM leads
     WHERE assigned_partner_id = v_partner_id AND parent_phone = ''+6591101006''
     ORDER BY id LIMIT 1;

    IF v_lead_lost_id IS NULL THEN
        INSERT INTO leads (
            partner_id, source_partner_id, assigned_partner_id, assigned_staff_id,
            parent_name, parent_phone, parent_email, child_name, source, stage,
            expected_value, note, interests, preferred_visit_date,
            converted_student_id, next_follow_up_at, last_activity_at, created_at, updated_at
        ) VALUES (
            v_partner_id, v_partner_id, v_partner_id, NULL,
            ''[DEMO KPI LOST SG] Michael Chua'', ''+6591101006'', ''lost.sg.demo@moovpark.local'',
            ''Ryan Chua'', ''OTHER'', ''LOST'', 650,
            ''[DEMO SALES SG] Lost sample lead. Claim not needed for recording.'',
            ''Intro robotics'', NULL,
            NULL, NULL, v_now - INTERVAL ''7 days'',
            v_now - INTERVAL ''20 days'', v_now - INTERVAL ''7 days''
        ) RETURNING id INTO v_lead_lost_id;
    ELSE
        UPDATE leads SET
            partner_id = v_partner_id, source_partner_id = v_partner_id, assigned_partner_id = v_partner_id,
            assigned_staff_id = NULL, parent_name = ''[DEMO KPI LOST SG] Michael Chua'',
            parent_email = ''lost.sg.demo@moovpark.local'', child_name = ''Ryan Chua'', source = ''OTHER'',
            stage = ''LOST'', expected_value = 650,
            note = ''[DEMO SALES SG] Lost sample lead. Claim not needed for recording.'',
            interests = ''Intro robotics'', preferred_visit_date = NULL,
            next_follow_up_at = NULL, last_activity_at = v_now - INTERVAL ''7 days'', updated_at = v_now
        WHERE id = v_lead_lost_id;
    END IF;

    -- Activity/timeline uses NULL actor because no staff account is touched by this script.
    IF NOT EXISTS (
        SELECT 1 FROM lead_activities
        WHERE lead_id = v_lead_trial_id
          AND content = ''[DEMO SALES SG] Trial was successful and parent agreed to enrol.''
    ) THEN
        INSERT INTO lead_activities (
            lead_id, actor_staff_id, type, outcome, content,
            duration_seconds, occurred_at, created_at
        ) VALUES (
            v_lead_trial_id, NULL, ''CALL'', ''ANSWERED'',
            ''[DEMO SALES SG] Trial was successful and parent agreed to enrol.'',
            420, v_now - INTERVAL ''1 day'', v_now - INTERVAL ''1 day''
        );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM lead_activities
        WHERE lead_id = v_lead_overdue_id
          AND content = ''[DEMO SALES SG] Parent was busy and asked for a callback.''
    ) THEN
        INSERT INTO lead_activities (
            lead_id, actor_staff_id, type, outcome, content,
            duration_seconds, occurred_at, created_at
        ) VALUES (
            v_lead_overdue_id, NULL, ''CALL'', ''CALLBACK_LATER'',
            ''[DEMO SALES SG] Parent was busy and asked for a callback.'',
            95, v_now - INTERVAL ''2 days'', v_now - INTERVAL ''2 days''
        );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM lead_stage_events WHERE lead_id = v_lead_trial_id AND to_stage = ''TRIAL'') THEN
        INSERT INTO lead_stage_events (lead_id, from_stage, to_stage, actor_staff_id, created_at)
        VALUES
            (v_lead_trial_id, NULL, ''NEW'', NULL, v_now - INTERVAL ''6 days''),
            (v_lead_trial_id, ''NEW'', ''CONTACTED'', NULL, v_now - INTERVAL ''5 days''),
            (v_lead_trial_id, ''CONTACTED'', ''CONSULTED'', NULL, v_now - INTERVAL ''3 days''),
            (v_lead_trial_id, ''CONSULTED'', ''TRIAL'', NULL, v_now - INTERVAL ''1 day'');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM lead_stage_events WHERE lead_id = v_lead_won_id AND to_stage = ''WON'') THEN
        INSERT INTO lead_stage_events (lead_id, from_stage, to_stage, actor_staff_id, created_at)
        VALUES
            (v_lead_won_id, NULL, ''NEW'', NULL, v_now - INTERVAL ''12 days''),
            (v_lead_won_id, ''NEW'', ''CONTACTED'', NULL, v_now - INTERVAL ''11 days''),
            (v_lead_won_id, ''CONTACTED'', ''CONSULTED'', NULL, v_now - INTERVAL ''9 days''),
            (v_lead_won_id, ''CONSULTED'', ''TRIAL'', NULL, v_now - INTERVAL ''6 days''),
            (v_lead_won_id, ''TRIAL'', ''WON'', NULL, v_now - INTERVAL ''4 days'');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM lead_stage_events WHERE lead_id = v_lead_lost_id AND to_stage = ''LOST'') THEN
        INSERT INTO lead_stage_events (lead_id, from_stage, to_stage, actor_staff_id, created_at)
        VALUES
            (v_lead_lost_id, NULL, ''NEW'', NULL, v_now - INTERVAL ''20 days''),
            (v_lead_lost_id, ''NEW'', ''CONTACTED'', NULL, v_now - INTERVAL ''18 days''),
            (v_lead_lost_id, ''CONTACTED'', ''CONSULTED'', NULL, v_now - INTERVAL ''12 days''),
            (v_lead_lost_id, ''CONSULTED'', ''LOST'', NULL, v_now - INTERVAL ''7 days'');
    END IF;

    -- Runtime integrity checks. Any miss rolls the whole transaction back.
    IF EXISTS (
        SELECT 1
          FROM leads l
          LEFT JOIN partners ap ON ap.id = l.assigned_partner_id
          LEFT JOIN partners sp ON sp.id = l.source_partner_id
         WHERE l.assigned_partner_id = v_partner_id
           AND l.parent_phone LIKE ''+659110100_''
           AND (ap.id IS NULL OR sp.id IS NULL OR l.partner_id <> l.assigned_partner_id)
    ) THEN
        RAISE EXCEPTION ''At least one demo lead has a broken partner logical reference.'';
    END IF;

    IF EXISTS (
        SELECT 1 FROM leads
         WHERE assigned_partner_id = v_partner_id
           AND parent_phone LIKE ''+659110100_''
           AND assigned_staff_id IS NOT NULL
    ) THEN
        RAISE EXCEPTION ''At least one demo lead is assigned. This script must leave every demo lead unassigned for SALES to claim.'';
    END IF;

    RAISE NOTICE ''SALES lead-only demo seed OK. partner_id=%, unassigned_leads=%'',
        v_partner_id,
        (SELECT COUNT(*) FROM leads WHERE assigned_partner_id = v_partner_id AND parent_phone LIKE ''+659110100_'' AND assigned_staff_id IS NULL);
END' LANGUAGE plpgsql;

COMMIT;

-- Result set: expected demo coverage. Every value should be OK.
SELECT check_name, actual_count, minimum_count,
       CASE WHEN actual_count >= minimum_count THEN 'OK' ELSE 'MISSING' END AS result
FROM (
    SELECT 'demo leads' AS check_name, COUNT(*)::bigint AS actual_count, 6::bigint AS minimum_count
    FROM leads
    WHERE parent_phone LIKE '+659110100_'
    UNION ALL
    SELECT 'unassigned demo leads', COUNT(*), 6
    FROM leads
    WHERE parent_phone LIKE '+659110100_' AND assigned_staff_id IS NULL
    UNION ALL
    SELECT 'claim lead', COUNT(*), 1
    FROM leads
    WHERE parent_phone = '+6591101001' AND assigned_staff_id IS NULL AND stage = 'NEW'
    UNION ALL
    SELECT 'convert lead', COUNT(*), 1
    FROM leads
    WHERE parent_phone = '+6591101004' AND assigned_staff_id IS NULL AND stage = 'TRIAL'
    UNION ALL
    SELECT 'lead activities', COUNT(*), 2
    FROM lead_activities a
    JOIN leads l ON l.id = a.lead_id
    WHERE l.parent_phone LIKE '+659110100_'
) checks
ORDER BY check_name;

