package com.moovpark.moovparkbackend.utils;

import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dich cho message API cua luong auth /affiliate (login, forgot-password,
 * change-password) — mirror y het StudentImportI18n: FE /affiliate da co i18n 6
 * ngon ngu (dictionaries/affiliate) tu 2026-07-31, nhung message loi tra ve tu
 * BE (BadCredentials, account chua duyet, doi mat khau sai...) van hardcode tieng
 * Viet. Toast tren FE se lech ngon ngu voi phan con lai cua trang.
 *
 * WHY tu cuon catalog thay vi Spring MessageSource? -> Dong bo phong cach codebase
 * hien tai (khong co messages*.properties), xem StudentImportI18n javadoc.
 */
public final class AffiliateAuthI18n {

    private AffiliateAuthI18n() {}

    /**
     * Fallback khi lang khong co bang dich trong catalog nay.
     *
     * <p>WHY "en" chu khong phai "vi"? Catalog nay chi phu 6 ngon ngu dau. Mo them
     * ngon ngu giao dien (fr/es) ma chua kip soan bang dich thi user Phap/Tay Ban Nha
     * nhan tieng Viet — te hon nhieu so voi tieng Anh. Voi 6 ngon ngu cu khong doi gi
     * vi chung deu co bang rieng, khong bao gio roi vao fallback.</p>
     */
    private static final String FALLBACK = "en";

    public enum Key {
        ERR_BAD_CREDENTIALS,
        ERR_NOT_ACTIVE,
        ERR_GENERIC,
        ERR_EMAIL_REQUIRED,
        MSG_FORGOT_SENT,
        ERR_CURRENT_PASSWORD_WRONG,
    }

    private static final Map<Key, String> VI = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);
    private static final Map<Key, String> ZH = new EnumMap<>(Key.class);
    private static final Map<Key, String> TH = new EnumMap<>(Key.class);
    private static final Map<Key, String> ID = new EnumMap<>(Key.class);
    private static final Map<Key, String> MS = new EnumMap<>(Key.class);

    private static final Map<String, Map<Key, String>> BY_LANG = Map.of(
            "vi", VI, "en", EN, "zh", ZH, "th", TH, "id", ID, "ms", MS);

    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        reg(Key.ERR_BAD_CREDENTIALS,
                "Email hoặc mật khẩu không đúng.", "Incorrect email or password.", "邮箱或密码不正确。",
                "อีเมลหรือรหัสผ่านไม่ถูกต้อง", "Email atau kata sandi salah.", "E-mel atau kata laluan salah.");
        reg(Key.ERR_NOT_ACTIVE,
                "Tài khoản không tồn tại hoặc chưa được duyệt.",
                "Account not found or not yet approved.",
                "账户不存在或尚未通过审核。",
                "ไม่พบบัญชีหรือยังไม่ได้รับการอนุมัติ",
                "Akun tidak ditemukan atau belum disetujui.",
                "Akaun tidak dijumpai atau belum diluluskan.");
        reg(Key.ERR_GENERIC,
                "Đã có lỗi xảy ra.", "Something went wrong.", "出现错误，请重试。",
                "เกิดข้อผิดพลาด กรุณาลองใหม่อีกครั้ง", "Terjadi kesalahan.", "Berlaku ralat.");
        reg(Key.ERR_EMAIL_REQUIRED,
                "Vui lòng nhập email.", "Email is required.", "请输入电子邮箱。",
                "กรุณากรอกอีเมล", "Email wajib diisi.", "E-mel diperlukan.");
        reg(Key.MSG_FORGOT_SENT,
                "Nếu email đã đăng ký, mật khẩu mới đã được gửi.",
                "If that email is registered, a new password has been sent.",
                "如果该邮箱已注册，新密码已发送。",
                "หากอีเมลนี้ลงทะเบียนไว้ ระบบได้ส่งรหัสผ่านใหม่ให้แล้ว",
                "Jika email tersebut terdaftar, kata sandi baru telah dikirim.",
                "Jika e-mel itu berdaftar, kata laluan baharu telah dihantar.");
        reg(Key.ERR_CURRENT_PASSWORD_WRONG,
                "Mật khẩu hiện tại không đúng.", "Current password is incorrect.", "当前密码不正确。",
                "รหัสผ่านปัจจุบันไม่ถูกต้อง", "Kata sandi saat ini salah.", "Kata laluan semasa salah.");
    }

    public static String t(String lang, Key key) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String msg = table.get(key);
        return msg != null ? msg : BY_LANG.get(FALLBACK).get(key);
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase();
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
