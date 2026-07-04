-- i18n cache cho Lesson (title/content/description) — auto-dịch qua TranslationListener.
ALTER TABLE lessons ADD COLUMN title_i18n TEXT;
ALTER TABLE lessons ADD COLUMN content_i18n TEXT;
ALTER TABLE lessons ADD COLUMN description_i18n TEXT;
