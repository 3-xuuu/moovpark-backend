UPDATE academy_courses
SET cover_image_url = replace(
    regexp_replace(cover_image_url, '\.png$', '.webp'),
    '/images/academy-banners/',
    'https://storage.googleapis.com/moovpark-media/web/academy-banners/'
)
WHERE cover_image_url IN (
    '/images/academy-banners/academic-programs.png',
    '/images/academy-banners/accounting-finance.png',
    '/images/academy-banners/branch-management.png',
    '/images/academy-banners/center-operations.png',
    '/images/academy-banners/complex-network-operations.png',
    '/images/academy-banners/gate-scanning-checkin.png',
    '/images/academy-banners/hr-people-operations.png',
    '/images/academy-banners/parent-learning-portal.png',
    '/images/academy-banners/reception-front-desk.png',
    '/images/academy-banners/sales-admissions.png',
    '/images/academy-banners/teacher-classroom.png'
);
