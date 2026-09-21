-- Trial "Pioneer 1-Year Free": khoá read-only khi hết hạn thay vì demote luôn.
--
-- WHY tach khoi cot is_trial/subscription_expiry co san?
-- -> is_trial=true DA la trang thai binh thuong cua Center dang trong han dung
--    thu. Can 1 co day rieng danh dau "da het han VA bi khoa" de:
--      1. TrialReadOnlyFilter phan biet duoc "Trial con han" (ghi binh thuong)
--         voi "Trial het han" (chi doc/xuat) MA KHONG can tinh lai
--         subscription_expiry < now() tren MOI request (tranh doi lech gio
--         server/query gay flap trang thai).
--      2. Upgrade len goi tra phi chi can UPDATE 1 cot ro rang thay vi doan
--         nguoc "trial nay co dang bi khoa hay khong".
--
-- WHY gia han het ve 365 ngay ke tu NGAY DEPLOY thay vi giu nguyen han cu?
-- -> Chinh sach cu la 3 thang; nhieu Center dang dung thu da qua han hoac sap
--    het han theo chinh sach cu. Ap dung 1 nam moi hoi to ma khoa ho ngay dem
--    dau job chay la khong cong bang - ho chua tung duoc huong day du 1 nam
--    nhu cam ket moi. Gia han dong loat tu thoi diem migration nay chay dam
--    bao MOI Center Trial hien huu deu co it nhat 1 nam tron ke tu bay gio.
alter table partners
    add column if not exists trial_locked boolean not null default false;

comment on column partners.trial_locked is
    'true = Trial da het han, chi cho xem/xuat du lieu, chan moi thao tac tao/sua/xoa. Xem TrialReadOnlyFilter.';

update partners
   set trial_end_date      = now() + interval '365 days',
       subscription_expiry = now() + interval '365 days'
 where is_trial = true
   and plan_name = 'Trial';
