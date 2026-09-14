package com.moovpark.moovparkbackend.services.migration;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * 4 hình dạng file nguồn giả lập (MIGRATION_CENTER_PLAN B11 / SOURCE_FORMATS §7 [SF#12]) —
 * chưa có khách thật nên dựng theo cấu trúc đã khảo sát:
 *   (a) Excel tay VN: 1 sheet gộp HS+PH+lớp+nợ, tiêu đề trang trí + header 2 dòng, SĐT mất 0,
 *       ngày lẫn định dạng, 2 SĐT/ô.
 *   (b) Kiểu Jackrabbit/Sawyer: Family/Student/Enrollment tách sheet, First/Last, Location, UDF.
 *   (c) Kiểu POS (KiotViet): chỉ mã KH + tên + SĐT + công nợ → lead/khách hàng.
 *   (d) Kiểu PSE One: Birthday MM/DD/YYYY, Sex 0/1, Status 0/1/2, IDLocations.
 */
final class FakeSourceFiles {
    private FakeSourceFiles() {}

    static byte[] vietnameseHandmade() {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet s = wb.createSheet("DS hoc vien");
            row(s, 0, "DANH SÁCH HỌC VIÊN NĂM 2026");
            row(s, 1, "Trung tâm ABC");
            row(s, 2, "STT", "Họ và tên", "Ngày sinh", "Giới tính", "Lớp", "Họ tên PH", "SĐT", "Email", "Đã đóng", "Còn nợ", "Số buổi còn", "Ghi chú");
            row(s, 3, "1", "Nguyễn Minh An", "12/03/2018", "Nữ", "Ballet A", "Nguyễn Thị Hoa", "901234567", "", "2.400.000", "1.200.000", "8", "dị ứng sữa");
            row(s, 4, "2", "Nguyễn Minh Bình", "5/7/2020", "Nam", "Ballet A", "Nguyễn Thị Hoa", "+84 901 234 567", "hoa@example.com", "0", "0", "12", "");
            row(s, 5, "3", "Trần Gia Bảo", "2019-01-30", "nam", "Gym Nhí B", "Trần Văn Long / Lê Thị Mai", "0912 345 678 / 0987654321", "", "", "3,500,000", "", "");
            row(s, 6, "4", "", "", "", "", "", "", "", "", "", "", "");
            row(s, 7, "5", "Lê Hải Đăng", "31/12/2017", "Nam", "Lớp không tồn tại", "Lê Văn Hải", "0933 111 222", "hai@example.com", "", "", "", "");
            return bytes(wb);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    static byte[] jackrabbitLike() {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet fam = wb.createSheet("Families");
            row(fam, 0, "Family ID", "Contact First Name", "Contact Last Name", "Cell Phone", "Email", "Street Address", "City", "Location Code", "Balance Due", "Secondary Contact Name", "Secondary Contact Phone", "UDF Allergies");
            row(fam, 1, "F-1001", "Jane", "Smith", "(555) 010-2000", "jane@example.com", "1 Main St", "Austin", "MAIN", "120.00", "Bob Smith", "(555) 010-2001", "peanuts");
            Sheet st = wb.createSheet("Students");
            row(st, 0, "Student ID", "Family ID", "First Name", "Last Name", "Birth Date", "Gender", "Location Code");
            row(st, 1, "S-1", "F-1001", "Lily", "Smith", "03/12/2018", "F", "MAIN");
            row(st, 2, "S-2", "F-1001", "Max", "Smith", "11/30/2020", "M", "MAIN");
            Sheet en = wb.createSheet("Enrollments");
            row(en, 0, "Student ID", "Class ID", "Class Name", "Enroll Date");
            row(en, 1, "S-1", "C-77", "Ballet Level 1", "01/15/2026");
            return bytes(wb);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    static byte[] posLike() {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet s = wb.createSheet("KhachHang");
            row(s, 0, "Mã khách hàng", "Tên khách hàng", "Điện thoại", "Tổng mua", "Công nợ", "Ghi chú");
            row(s, 1, "KH000123", "Phạm Thu Trang", "0977123456", "12.000.000", "1.500.000", "quan tâm lớp bơi");
            row(s, 2, "KH000124", "Đỗ Văn Nam", "0977123457", "0", "0", "");
            row(s, 3, "KH000125", "Phạm Thu Trang", "0977123456", "1.000.000", "0", "trùng SĐT");
            return bytes(wb);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    static byte[] pseOneLike() {
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet s = wb.createSheet("Students");
            row(s, 0, "IDLocations", "StudentCode", "FullName", "Birthday", "Sex", "Status", "ParentName", "ParentPhone", "ClassName");
            row(s, 1, "CS1", "HS0001", "Vũ Anh Thư", "01/31/2010", "0", "1", "Vũ Văn Tài", "0905000001", "English Kids 1");
            row(s, 2, "CS1", "HS0002", "Vũ Anh Tuấn", "12/05/2012", "1", "2", "Vũ Văn Tài", "0905000001", "English Kids 2");
            row(s, 3, "CS2", "HS0003", "Hoàng Yến", "07/04/2015", "0", "0", "Hoàng Văn Sơn", "0905000002", "");
            return bytes(wb);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    static List<byte[]> all() {
        return List.of(vietnameseHandmade(), jackrabbitLike(), posLike(), pseOneLike());
    }

    private static void row(Sheet s, int r, String... cells) {
        Row row = s.createRow(r);
        for (int i = 0; i < cells.length; i++) row.createCell(i).setCellValue(cells[i]);
    }

    private static byte[] bytes(Workbook wb) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wb.write(out);
            return out.toByteArray();
        }
    }
}
