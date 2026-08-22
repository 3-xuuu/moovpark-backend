-- =============================================================================
-- MoovPark - HR / ACADEMY video demo data seed (Singapore)
-- PostgreSQL 14+
--
-- This script creates demo data specifically tailored for recording HR videos
-- according to docs/ACADEMY_HR_VIDEO_SCRIPT.md:
--   - 1 DRAFT Job Post (to demo publishing in Video 1)
--   - 1 PUBLISHED Job Post (with full details for candidate pipeline)
--   - Candidates across all 6 Kanban stages (NEW, SCREENING, INTERVIEW, OFFER, HIRED, REJECTED)
--   - 1 candidate with CV/video profile (to demo profile viewer)
--   - 1 candidate in INTERVIEW with scheduled interview & Join button
--   - 1 candidate in INTERVIEW without scheduled interview (to demo Schedule Interview modal)
--   - 1 candidate in OFFER stage (to demo Hire flow)
--   - Staff members on /admin/staff (to demo edit & toggle active status)
--
-- Before running, set v_partner_id below to your demo tenant id (default = 4).
-- Safe to rerun: matched by email / phone / slug.
-- =============================================================================

BEGIN;

DO '
DECLARE
    -- CHANGE THIS to your existing demo tenant id.
    v_partner_id              integer := 4;

    v_now                     timestamp := CURRENT_TIMESTAMP::timestamp;
    v_missing_columns         text;

    -- Job post IDs
    v_job_draft_id            integer;
    v_job_pub_id              integer;

    -- Category IDs
    v_cat_ta_id               integer;
    v_cat_teacher_id          integer;
    v_cat_frontdesk_id        integer;
    v_cat_janitor_id          integer;

    -- Talent profile IDs
    v_talent_new_id           integer;
    v_talent_screening_id     integer;
    v_talent_interview_sched_id integer;
    v_talent_interview_nosched_id integer;
    v_talent_offer_id         integer;
    v_talent_hired_id         integer;
    v_talent_rejected_id      integer;

    -- Job application IDs
    v_app_new_id              integer;
    v_app_screening_id        integer;
    v_app_interview_sched_id  integer;
    v_app_interview_nosched_id integer;
    v_app_offer_id            integer;
    v_app_hired_id            integer;
    v_app_rejected_id         integer;

    -- Staff IDs
    v_staff_chloe_id          integer;
    v_staff_marcus_id         integer;
    v_staff_kevin_id          integer;
BEGIN
    -- -------------------------------------------------------------------------
    -- 0. Fail fast when required schema components are missing.
    -- -------------------------------------------------------------------------
    IF NOT EXISTS (SELECT 1 FROM partners WHERE id = v_partner_id) THEN
        RAISE EXCEPTION ''Partner id % was not found. Set v_partner_id to your existing demo tenant id.'', v_partner_id;
    END IF;

    -- Resolve category IDs
    SELECT id INTO v_cat_ta_id FROM job_categories WHERE code = ''TEACHING_ASSISTANT'';
    SELECT id INTO v_cat_teacher_id FROM job_categories WHERE code = ''TEACHER'';
    SELECT id INTO v_cat_frontdesk_id FROM job_categories WHERE code = ''FRONT_DESK'';
    SELECT id INTO v_cat_janitor_id FROM job_categories WHERE code = ''JANITOR'';

    -- -------------------------------------------------------------------------
    -- 1. Demo Job Posts
    -- -------------------------------------------------------------------------

    -- 1a. DRAFT Job Post (Used in Video 1 to demo clicking "Publish")
    SELECT id INTO v_job_draft_id FROM job_posts
     WHERE partner_id = v_partner_id AND slug = ''demo-hr-sg-part-time-coach-assistant''
     LIMIT 1;

    IF v_job_draft_id IS NULL THEN
        INSERT INTO job_posts (
            partner_id, title, slug, employment_type, salary_min, salary_max, salary_currency,
            country, province, headcount, work_address, min_years_exp, working_hours,
            contact_name, contact_phone, description, requirements, benefits,
            status, published_at, is_urgent, job_category_id, created_at, updated_at
        ) VALUES (
            v_partner_id, ''[DEMO HR SG] Part-time Coach Assistant'', ''demo-hr-sg-part-time-coach-assistant'',
            ''PART_TIME'', 1200, 1800, ''SGD'', ''SG'', ''Singapore'', 2, ''10 Anson Road, Singapore'', 1,
            ''Weekdays 16:00-20:00, weekends flexible'', ''HR MoovPark'', ''+6591000000'',
            ''Support class operations, assist coach during sessions, and help prepare equipment.'',
            E''Experience working with children\nGood communication in English\nAvailable on weekends'',
            E''Training provided\nFlexible part-time schedule\nGrowth path to full coach role'',
            ''DRAFT'', NULL, TRUE, v_cat_ta_id, v_now - INTERVAL ''1 day'', v_now
        ) RETURNING id INTO v_job_draft_id;
    ELSE
        UPDATE job_posts SET
            title = ''[DEMO HR SG] Part-time Coach Assistant'',
            employment_type = ''PART_TIME'', salary_min = 1200, salary_max = 1800, salary_currency = ''SGD'',
            country = ''SG'', province = ''Singapore'', headcount = 2, work_address = ''10 Anson Road, Singapore'',
            min_years_exp = 1, working_hours = ''Weekdays 16:00-20:00, weekends flexible'',
            contact_name = ''HR MoovPark'', contact_phone = ''+6591000000'',
            description = ''Support class operations, assist coach during sessions, and help prepare equipment.'',
            requirements = E''Experience working with children\nGood communication in English\nAvailable on weekends'',
            benefits = E''Training provided\nFlexible part-time schedule\nGrowth path to full coach role'',
            status = ''DRAFT'', published_at = NULL, is_urgent = TRUE, job_category_id = v_cat_ta_id, updated_at = v_now
        WHERE id = v_job_draft_id;
    END IF;

    -- 1b. PUBLISHED Job Post (Main job post with candidate Kanban for Video 2)
    SELECT id INTO v_job_pub_id FROM job_posts
     WHERE partner_id = v_partner_id AND slug = ''demo-hr-sg-senior-robotics-lead-coach''
     LIMIT 1;

    IF v_job_pub_id IS NULL THEN
        INSERT INTO job_posts (
            partner_id, title, slug, employment_type, salary_min, salary_max, salary_currency,
            country, province, headcount, work_address, min_years_exp, working_hours,
            contact_name, contact_phone, description, requirements, benefits,
            status, published_at, is_urgent, job_category_id, created_at, updated_at
        ) VALUES (
            v_partner_id, ''[DEMO HR SG] Senior Robotics Lead Coach'', ''demo-hr-sg-senior-robotics-lead-coach'',
            ''FULL_TIME'', 3500, 5000, ''SGD'', ''SG'', ''Singapore'', 3, ''Orchard Road Branch, Singapore'', 3,
            ''Full-time (40h/week)'', ''HR Recruitment Team'', ''+6591234567'',
            ''Lead STEAM & Robotics classes, develop curriculum activities, and mentor junior teaching assistants.'',
            E''Degree in Education, Engineering, or CS\n3+ years teaching robotics (LEGO/Arduino/Python)\nStrong leadership and communication skills'',
            E''Competitive salary & bonuses\nProfessional development budget\nHealth insurance & flexible leave'',
            ''PUBLISHED'', v_now - INTERVAL ''5 days'', TRUE, v_cat_teacher_id, v_now - INTERVAL ''5 days'', v_now
        ) RETURNING id INTO v_job_pub_id;
    ELSE
        UPDATE job_posts SET
            title = ''[DEMO HR SG] Senior Robotics Lead Coach'',
            employment_type = ''FULL_TIME'', salary_min = 3500, salary_max = 5000, salary_currency = ''SGD'',
            country = ''SG'', province = ''Singapore'', headcount = 3, work_address = ''Orchard Road Branch, Singapore'',
            min_years_exp = 3, working_hours = ''Full-time (40h/week)'',
            contact_name = ''HR Recruitment Team'', contact_phone = ''+6591234567'',
            description = ''Lead STEAM & Robotics classes, develop curriculum activities, and mentor junior teaching assistants.'',
            requirements = E''Degree in Education, Engineering, or CS\n3+ years teaching robotics (LEGO/Arduino/Python)\nStrong leadership and communication skills'',
            benefits = E''Competitive salary & bonuses\nProfessional development budget\nHealth insurance & flexible leave'',
            status = ''PUBLISHED'', published_at = v_now - INTERVAL ''5 days'', is_urgent = TRUE, job_category_id = v_cat_teacher_id, updated_at = v_now
        WHERE id = v_job_pub_id;
    END IF;

    -- -------------------------------------------------------------------------
    -- 2. Talent Profiles & Applications (6 Stages for Kanban demo)
    -- -------------------------------------------------------------------------

    -- 2a. Stage: NEW
    SELECT id INTO v_talent_new_id FROM talent_profiles WHERE email = ''alex.tan.demo@moovpark.local'';
    IF v_talent_new_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, video_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''alex.tan.demo@moovpark.local'', ''[DEMO HR SG] Alex Tan'', ''+6592110001'', ''Junior STEM Educator'', 2, ''https://moovpark.com/demo/cv-alex-tan.pdf'', ''https://moovpark.com/demo/intro-alex-tan.mp4'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''3 days'', v_now)
        RETURNING id INTO v_talent_new_id;
    END IF;

    SELECT id INTO v_app_new_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_new_id;
    IF v_app_new_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_new_id, ''NEW'', ''Applied via Talent Portal. 2 years experience in STEM workshops.'', 4, v_now - INTERVAL ''3 days'', v_now)
        RETURNING id INTO v_app_new_id;
    ELSE
        UPDATE job_applications SET stage = ''NEW'', note = ''Applied via Talent Portal. 2 years experience in STEM workshops.'', updated_at = v_now WHERE id = v_app_new_id;
    END IF;

    -- 2b. Stage: SCREENING (With CV & Video profile view)
    SELECT id INTO v_talent_screening_id FROM talent_profiles WHERE email = ''david.chen.demo@moovpark.local'';
    IF v_talent_screening_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, bio, skills, cv_url, video_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''david.chen.demo@moovpark.local'', ''[DEMO HR SG] David Chen'', ''+6592110002'', ''Experienced Robotics Instructor'', 4, ''Passionate about inspiring young minds through LEGO EV3 & SPIKE Prime.'', ''Robotics, Python, LEGO SPIKE, Classroom Management'', ''https://moovpark.com/demo/cv-david-chen.pdf'', ''https://moovpark.com/demo/intro-david-chen.mp4'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''4 days'', v_now)
        RETURNING id INTO v_talent_screening_id;
    END IF;

    SELECT id INTO v_app_screening_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_screening_id;
    IF v_app_screening_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_screening_id, ''SCREENING'', ''Screened resume and video intro. Strong technical background.'', 5, v_now - INTERVAL ''4 days'', v_now)
        RETURNING id INTO v_app_screening_id;
    ELSE
        UPDATE job_applications SET stage = ''SCREENING'', note = ''Screened resume and video intro. Strong technical background.'', updated_at = v_now WHERE id = v_app_screening_id;
    END IF;

    -- 2c. Stage: INTERVIEW (With scheduled interview & Join button)
    SELECT id INTO v_talent_interview_sched_id FROM talent_profiles WHERE email = ''emily.wong.demo@moovpark.local'';
    IF v_talent_interview_sched_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, video_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''emily.wong.demo@moovpark.local'', ''[DEMO HR SG] Emily Wong'', ''+6592110003'', ''LEGO Education Specialist'', 3, ''https://moovpark.com/demo/cv-emily-wong.pdf'', ''https://moovpark.com/demo/intro-emily-wong.mp4'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''4 days'', v_now)
        RETURNING id INTO v_talent_interview_sched_id;
    END IF;

    SELECT id INTO v_app_interview_sched_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_interview_sched_id;
    IF v_app_interview_sched_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_interview_sched_id, ''INTERVIEW'', ''Interview scheduled for technical trial & teaching demonstration.'', 5, v_now - INTERVAL ''4 days'', v_now)
        RETURNING id INTO v_app_interview_sched_id;
    ELSE
        UPDATE job_applications SET stage = ''INTERVIEW'', note = ''Interview scheduled for technical trial & teaching demonstration.'', updated_at = v_now WHERE id = v_app_interview_sched_id;
    END IF;

    -- Insert scheduled interview record for Emily Wong
    IF NOT EXISTS (SELECT 1 FROM job_interviews WHERE job_application_id = v_app_interview_sched_id) THEN
        INSERT INTO job_interviews (job_application_id, scheduled_at, duration_minutes, note, hybelive_code, hybelive_deep_link, status, created_at, updated_at)
        VALUES (v_app_interview_sched_id, v_now + INTERVAL ''1 day'', 45, ''Technical trial & teaching demonstration.'', ''DEMO-HR-INTERVIEW-01'', ''/admin/recruitment/interview/DEMO-HR-INTERVIEW-01'', ''SCHEDULED'', v_now - INTERVAL ''1 day'', v_now);
    END IF;

    -- 2d. Stage: INTERVIEW (Without scheduled interview - to demo "Schedule Interview" modal button)
    SELECT id INTO v_talent_interview_nosched_id FROM talent_profiles WHERE email = ''james.leong.demo@moovpark.local'';
    IF v_talent_interview_nosched_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''james.leong.demo@moovpark.local'', ''[DEMO HR SG] James Leong'', ''+6592110004'', ''Coding & Robotics Tutor'', 2, ''https://moovpark.com/demo/cv-james-leong.pdf'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''2 days'', v_now)
        RETURNING id INTO v_talent_interview_nosched_id;
    END IF;

    SELECT id INTO v_app_interview_nosched_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_interview_nosched_id;
    IF v_app_interview_nosched_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_interview_nosched_id, ''INTERVIEW'', ''Passed screening. Ready to schedule interview in video.'', 4, v_now - INTERVAL ''2 days'', v_now)
        RETURNING id INTO v_app_interview_nosched_id;
    ELSE
        UPDATE job_applications SET stage = ''INTERVIEW'', note = ''Passed screening. Ready to schedule interview in video.'', updated_at = v_now WHERE id = v_app_interview_nosched_id;
    END IF;

    -- 2e. Stage: OFFER (Ready to click "Hire" action in Video 2)
    SELECT id INTO v_talent_offer_id FROM talent_profiles WHERE email = ''sophia.lim.demo@moovpark.local'';
    IF v_talent_offer_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''sophia.lim.demo@moovpark.local'', ''[DEMO HR SG] Sophia Lim'', ''+6592110005'', ''Senior STEAM Coach'', 5, ''https://moovpark.com/demo/cv-sophia-lim.pdf'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''6 days'', v_now)
        RETURNING id INTO v_talent_offer_id;
    END IF;

    SELECT id INTO v_app_offer_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_offer_id;
    IF v_app_offer_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_offer_id, ''OFFER'', ''Offer letter sent ($4,500/mo). Ready for Hire action during recording.'', 5, v_now - INTERVAL ''5 days'', v_now)
        RETURNING id INTO v_app_offer_id;
    ELSE
        UPDATE job_applications SET stage = ''OFFER'', note = ''Offer letter sent ($4,500/mo). Ready for Hire action during recording.'', updated_at = v_now WHERE id = v_app_offer_id;
    END IF;

    -- 2f. Stage: HIRED
    SELECT id INTO v_talent_hired_id FROM talent_profiles WHERE email = ''michael.zhang.demo@moovpark.local'';
    IF v_talent_hired_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''michael.zhang.demo@moovpark.local'', ''[DEMO HR SG] Michael Zhang'', ''+6592110006'', ''Robotics Master Coach'', 6, ''https://moovpark.com/demo/cv-michael-zhang.pdf'', ''SG'', ''Singapore'', false, v_now - INTERVAL ''10 days'', v_now)
        RETURNING id INTO v_talent_hired_id;
    END IF;

    SELECT id INTO v_app_hired_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_hired_id;
    IF v_app_hired_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, responded_at, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_hired_id, ''HIRED'', ''Successfully hired as Lead Coach.'', 5, v_now - INTERVAL ''2 days'', v_now - INTERVAL ''10 days'', v_now)
        RETURNING id INTO v_app_hired_id;
    ELSE
        UPDATE job_applications SET stage = ''HIRED'', note = ''Successfully hired as Lead Coach.'', updated_at = v_now WHERE id = v_app_hired_id;
    END IF;

    -- 2g. Stage: REJECTED
    SELECT id INTO v_talent_rejected_id FROM talent_profiles WHERE email = ''rachel.koh.demo@moovpark.local'';
    IF v_talent_rejected_id IS NULL THEN
        INSERT INTO talent_profiles (email, full_name, phone, headline, years_exp, cv_url, country, province, open_to_work, created_at, updated_at)
        VALUES (''rachel.koh.demo@moovpark.local'', ''[DEMO HR SG] Rachel Koh'', ''+6592110007'', ''Entry Level Assistant'', 1, ''https://moovpark.com/demo/cv-rachel-koh.pdf'', ''SG'', ''Singapore'', true, v_now - INTERVAL ''8 days'', v_now)
        RETURNING id INTO v_talent_rejected_id;
    END IF;

    SELECT id INTO v_app_rejected_id FROM job_applications WHERE job_post_id = v_job_pub_id AND talent_profile_id = v_talent_rejected_id;
    IF v_app_rejected_id IS NULL THEN
        INSERT INTO job_applications (job_post_id, talent_profile_id, stage, note, rating, responded_at, created_at, updated_at)
        VALUES (v_job_pub_id, v_talent_rejected_id, ''REJECTED'', ''Skill set does not match senior lead coach requirement.'', 2, v_now - INTERVAL ''6 days'', v_now - INTERVAL ''8 days'', v_now)
        RETURNING id INTO v_app_rejected_id;
    ELSE
        UPDATE job_applications SET stage = ''REJECTED'', note = ''Skill set does not match senior lead coach requirement.'', updated_at = v_now WHERE id = v_app_rejected_id;
    END IF;

    -- -------------------------------------------------------------------------
    -- 3. Staff Data for Video 3 (/admin/staff)
    -- -------------------------------------------------------------------------

    -- 3a. Active Staff with Account (Chloe Lim - to demo edit and toggle active status)
    SELECT id INTO v_staff_chloe_id FROM staffs WHERE partner_id = v_partner_id AND phone = ''+6591883001'';
    IF v_staff_chloe_id IS NULL THEN
        INSERT INTO staffs (partner_id, full_name, email, phone, position, role, is_active, job_category_id, created_at, updated_at)
        VALUES (v_partner_id, ''[DEMO HR SG] Chloe Lim'', ''chloe.lim.hr.demo@moovpark.local'', ''+6591883001'', ''Part-time Operations Assistant'', ''RECEPTION'', TRUE, v_cat_frontdesk_id, v_now - INTERVAL ''15 days'', v_now)
        RETURNING id INTO v_staff_chloe_id;
    ELSE
        UPDATE staffs SET
            full_name = ''[DEMO HR SG] Chloe Lim'', email = ''chloe.lim.hr.demo@moovpark.local'',
            position = ''Part-time Operations Assistant'', role = ''RECEPTION'', is_active = TRUE,
            job_category_id = v_cat_frontdesk_id, updated_at = v_now
        WHERE id = v_staff_chloe_id;
    END IF;

    -- 3b. Active Staff WITHOUT Account (Marcus Tan - category Janitor/Facility)
    SELECT id INTO v_staff_marcus_id FROM staffs WHERE partner_id = v_partner_id AND phone = ''+6591883002'';
    IF v_staff_marcus_id IS NULL THEN
        INSERT INTO staffs (partner_id, full_name, email, phone, position, role, user_id, is_active, job_category_id, created_at, updated_at)
        VALUES (v_partner_id, ''[DEMO HR SG] Marcus Tan'', ''marcus.tan.demo@moovpark.local'', ''+6591883002'', ''Facilities Support'', NULL, NULL, TRUE, v_cat_janitor_id, v_now - INTERVAL ''10 days'', v_now)
        RETURNING id INTO v_staff_marcus_id;
    ELSE
        UPDATE staffs SET
            full_name = ''[DEMO HR SG] Marcus Tan'', email = ''marcus.tan.demo@moovpark.local'',
            position = ''Facilities Support'', role = NULL, user_id = NULL, is_active = TRUE,
            job_category_id = v_cat_janitor_id, updated_at = v_now
        WHERE id = v_staff_marcus_id;
    END IF;

    -- 3c. Inactive Staff (Kevin Ho - to demo inactive filter/toggle)
    SELECT id INTO v_staff_kevin_id FROM staffs WHERE partner_id = v_partner_id AND phone = ''+6591883003'';
    IF v_staff_kevin_id IS NULL THEN
        INSERT INTO staffs (partner_id, full_name, email, phone, position, role, is_active, job_category_id, created_at, updated_at)
        VALUES (v_partner_id, ''[DEMO HR SG] Kevin Ho'', ''kevin.ho.demo@moovpark.local'', ''+6591883003'', ''Former Receptionist'', ''RECEPTION'', FALSE, v_cat_frontdesk_id, v_now - INTERVAL ''30 days'', v_now)
        RETURNING id INTO v_staff_kevin_id;
    ELSE
        UPDATE staffs SET
            full_name = ''[DEMO HR SG] Kevin Ho'', email = ''kevin.ho.demo@moovpark.local'',
            position = ''Former Receptionist'', role = ''RECEPTION'', is_active = FALSE,
            job_category_id = v_cat_frontdesk_id, updated_at = v_now
        WHERE id = v_staff_kevin_id;
    END IF;

    RAISE NOTICE ''HR Video Demo seed complete! partner_id=%, job_draft_id=%, job_pub_id=%'', v_partner_id, v_job_draft_id, v_job_pub_id;
END' LANGUAGE plpgsql;

COMMIT;

-- -----------------------------------------------------------------------------
-- Verification output table
-- -----------------------------------------------------------------------------
SELECT check_name, actual_count, minimum_count,
       CASE WHEN actual_count >= minimum_count THEN 'OK' ELSE 'MISSING' END AS status
FROM (
    SELECT 'Demo Job Posts' AS check_name, COUNT(*)::bigint AS actual_count, 2::bigint AS minimum_count FROM job_posts WHERE title LIKE '[DEMO HR SG]%'
    UNION ALL
    SELECT 'Candidate Applications', COUNT(*), 7 FROM job_applications ja JOIN job_posts jp ON jp.id = ja.job_post_id WHERE jp.title LIKE '[DEMO HR SG]%'
    UNION ALL
    SELECT 'Scheduled Interviews', COUNT(*), 1 FROM job_interviews ji JOIN job_applications ja ON ja.id = ji.job_application_id JOIN talent_profiles tp ON tp.id = ja.talent_profile_id WHERE tp.email = 'emily.wong.demo@moovpark.local'
    UNION ALL
    SELECT 'Offer Stage Candidate', COUNT(*), 1 FROM job_applications ja JOIN talent_profiles tp ON tp.id = ja.talent_profile_id WHERE tp.email = 'sophia.lim.demo@moovpark.local' AND ja.stage = 'OFFER'
    UNION ALL
    SELECT 'Demo Staffs', COUNT(*), 3 FROM staffs WHERE full_name LIKE '[DEMO HR SG]%'
) checks
ORDER BY check_name;
