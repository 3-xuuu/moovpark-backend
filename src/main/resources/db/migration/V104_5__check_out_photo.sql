-- Check-out cũng phải chụp ảnh như check-in, để trung tâm thấy gia sư còn ở lớp tới cuối buổi.
ALTER TABLE check_ins ADD COLUMN check_out_photo_url character varying(255);
