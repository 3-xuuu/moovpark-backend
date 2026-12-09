package com.moovpark.moovparkbackend.services;

import java.util.List;

/**
 * Mọi field dịch được của NỘI DUNG HỆ THỐNG (Academy, gói dịch vụ): dùng chung cho mọi tenant nên không thuộc partner
 * nào. Nội dung của một tenant cụ thể nằm ở {@link TenantTranslationCatalog}.
 */
public interface SystemTranslationCatalog {
    List<TranslatableContentSavedEvent> scan();
}
