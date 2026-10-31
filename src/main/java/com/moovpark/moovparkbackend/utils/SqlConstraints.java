package com.moovpark.moovparkbackend.utils;

import org.postgresql.util.PSQLException;

import java.sql.SQLException;

/**
 * Đọc lỗi ràng buộc của Postgres từ chuỗi exception của Spring/Hibernate.
 *
 * <p>WHY phân loại theo <b>SQLState và tên constraint</b> chứ không theo chuỗi thông báo: Spring gộp UNIQUE (23505), FK
 * (23503), NOT NULL (23502) và CHECK (23514) vào cùng một {@code DataIntegrityViolationException}; chỉ UNIQUE mới là
 * "đến sau" còn lại là bug. Tên constraint lấy từ trường riêng driver gửi kèm, không parse câu thông báo (câu đó đổi
 * theo ngôn ngữ của server). Tách ra đây để {@code GlobalExceptionHandler} và các luồng cần phản ứng khác nhau theo
 * constraint (webhook CRM) dùng chung một cách đọc.</p>
 */
public final class SqlConstraints {

    /** SQLState chuẩn SQL (lớp 23): unique_violation. */
    public static final String SQLSTATE_UNIQUE_VIOLATION = "23505";

    private SqlConstraints() {
    }

    /**
     * {@link SQLException} đầu tiên trong chuỗi cause (Spring → Hibernate ConstraintViolationException → PSQLException).
     * Có chặn vòng lặp: một số exception trả chính nó làm cause.
     */
    public static SQLException findSqlException(Throwable ex) {
        Throwable current = ex;
        for (int depth = 0; current != null && depth < 32; depth++) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        return null;
    }

    public static boolean isUniqueViolation(Throwable ex) {
        SQLException sql = findSqlException(ex);
        return sql != null && SQLSTATE_UNIQUE_VIOLATION.equals(sql.getSQLState());
    }

    /** Tên constraint bị vi phạm; null nếu không phải lỗi SQL của Postgres hoặc driver không gửi tên. */
    public static String constraintName(Throwable ex) {
        return constraintNameOf(findSqlException(ex));
    }

    public static String constraintNameOf(SQLException sql) {
        if (sql instanceof PSQLException psql && psql.getServerErrorMessage() != null) {
            return psql.getServerErrorMessage().getConstraint();
        }
        return null;
    }
}
