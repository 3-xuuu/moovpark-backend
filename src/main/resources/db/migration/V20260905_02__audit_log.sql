-- Audit Log toan he thong — PRD "Bao mat & Tuan thu phap ly" (trang 13) yeu cau
-- "he thong luu vet thao tac (Audit Log) chong that thoat du lieu" — dieu kien
-- tien de truoc khi ban toi SOC2 Type II / ISO 27001 (audit trail la control
-- bat buoc dau tien, khong co no thi khong co gi de audit).
--
-- WHY chi ghi method+path+status+actor+ip, KHONG ghi request body?
-- -> Ghi nguyen body se vo tinh luu ca mat khau, so the, token vao log — chinh
--    thu ma audit log phai BAO VE chu khong phai lam lo them. Coarse-grained
--    (ai, lam gi o dau, luc nao, tu IP nao, ket qua the nao) la muc toi thieu
--    dung cua audit trail; chi tiet "doi truong nao tu gia tri gi" la buoc sau
--    neu can, phai thiet ke rieng tung entity de tranh leak.
create table audit_logs (
    id                bigserial primary key,
    occurred_at        timestamp not null default now(),
    actor_username     varchar(255),
    actor_role         varchar(50),
    actor_partner_id   integer,
    -- root tenant (Center/Complex goc) de query "audit log cua tenant X" gom
    -- ca zone con — cung logic resolve nhu PlanQuotaValidator/TrialReadOnlyFilter.
    root_partner_id    integer,
    http_method        varchar(10) not null,
    path               varchar(500) not null,
    status_code        integer not null,
    ip_address         varchar(64)
);

create index idx_audit_logs_root_partner_occurred on audit_logs (root_partner_id, occurred_at desc);
create index idx_audit_logs_occurred_at on audit_logs (occurred_at desc);
create index idx_audit_logs_actor_username on audit_logs (actor_username);

comment on table audit_logs is
    'Vet thao tac ghi (POST/PUT/PATCH/DELETE) toan he thong — xem AuditLogFilter.';
