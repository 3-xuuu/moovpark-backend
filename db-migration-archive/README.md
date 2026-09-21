# Migration lưu sử — trước V0 baseline (21/09/2026)

240 file trong thư mục này là toàn bộ `src/main/resources/db/migration/` **trước** khi baseline
lại schema. Chúng KHÔNG còn nằm trong đường Flyway quét (`classpath:db/migration`), KHÔNG được
đóng gói vào JAR, và KHÔNG được chạy lại ở bất kỳ môi trường nào.

**Vì sao dời ra thay vì xoá:** hiệu lực của 240 file này đã được gộp trọn vào
`db/migration/V0__baseline_schema.sql` (chụp nguyên bản schema prod ngày 21/09/2026 bằng
`pg_dump --schema-only`, xem `docs/ROLE-FIX-LOG.md` mục "TICKET V0 baseline"). Giữ lại ở đây
chỉ để tra cứu lịch sử — biết cột/bảng nào được thêm khi nào, vì lý do gì (mỗi file đều có
comment giải thích tại thời điểm viết).

**Xác nhận trước khi dời (`Flyway#info()` đối chiếu với `flyway_schema_history` thật của prod,
21/09/2026):** cả 240 file đều đã chạy trên prod (không file nào PENDING), không có dòng nào
trong `flyway_schema_history` thiếu file tương ứng. Chi tiết: `docs/ROLE-FIX-LOG.md`.

**KHÔNG thêm file mới vào thư mục này.** Migration mới (sau V0) đi thẳng vào
`src/main/resources/db/migration/`, version sau `0`.
