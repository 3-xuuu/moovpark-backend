package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PdfI18nTest {

    @Test
    void studentReportSupportsAllProductLocalesAndRegionalTags() {
        for (String lang : LanguageResolver.supportedLangs()) {
            assertThat(StudentReportI18n.t(lang, StudentReportI18n.Key.REPORT)).isNotBlank();
            assertThat(StudentReportI18n.t(lang, StudentReportI18n.Key.RESULTS)).isNotBlank();
        }
        assertThat(StudentReportI18n.t("vi-VN", StudentReportI18n.Key.REPORT))
                .isEqualTo(StudentReportI18n.t("vi", StudentReportI18n.Key.REPORT));
        assertThat(StudentReportI18n.t("unknown", StudentReportI18n.Key.REPORT)).isEqualTo("REPORT");
    }

    @Test
    void roiPdfSupportsAllProductLocalesAndFallsBackToEnglish() {
        for (String lang : LanguageResolver.supportedLangs()) {
            assertThat(PortalRoiPdfI18n.t(lang, PortalRoiPdfI18n.Key.TITLE)).isNotBlank();
            assertThat(PortalRoiPdfI18n.t(lang, PortalRoiPdfI18n.Key.DISCLAIMER)).isNotBlank();
        }
        assertThat(PortalRoiPdfI18n.t("fr-FR", PortalRoiPdfI18n.Key.INVESTOR))
                .isEqualTo(PortalRoiPdfI18n.t("fr", PortalRoiPdfI18n.Key.INVESTOR));
        assertThat(PortalRoiPdfI18n.t(null, PortalRoiPdfI18n.Key.TITLE)).isEqualTo("MoovPark ROI Scenario");
    }

    @Test
    void subscriptionEmailHasEveryKeyForAllProductLocales() {
        for (String lang : LanguageResolver.supportedLangs()) {
            for (SubscriptionEmailI18n.Key key : SubscriptionEmailI18n.Key.values()) {
                assertThat(SubscriptionEmailI18n.t(lang, key, "42")).isNotBlank();
            }
        }
        assertThat(SubscriptionEmailI18n.t("es-MX", SubscriptionEmailI18n.Key.TITLE))
                .isEqualTo("Pago realizado");
    }

    @Test
    void operationalPdfsHaveEveryKeyForAllProductLocales() {
        for (String lang : LanguageResolver.supportedLangs()) {
            for (AcademyCertificateI18n.Key key : AcademyCertificateI18n.Key.values()) {
                assertThat(AcademyCertificateI18n.t(lang, key)).as("academy %s/%s", lang, key).isNotBlank();
            }
            for (AttendanceReportI18n.Key key : AttendanceReportI18n.Key.values()) {
                assertThat(AttendanceReportI18n.t(lang, key, "3")).as("attendance %s/%s", lang, key).isNotBlank();
            }
            for (PayrollI18n.Key key : PayrollI18n.Key.values()) {
                assertThat(PayrollI18n.t(lang, key)).as("payroll %s/%s", lang, key).isNotBlank();
            }
            for (SchoolReportI18n.Key key : SchoolReportI18n.Key.values()) {
                assertThat(SchoolReportI18n.t(lang, key, "3", "4")).as("school report %s/%s", lang, key).isNotBlank();
            }
        }

        assertThat(AcademyCertificateI18n.t("fr-FR", AcademyCertificateI18n.Key.HEADING))
                .isEqualTo("CERTIFICAT DE RÉUSSITE");
        assertThat(AttendanceReportI18n.t("es_MX", AttendanceReportI18n.Key.TITLE))
                .isEqualTo("Informe de asistencia");
        assertThat(PayrollI18n.t("fr-CA", PayrollI18n.Key.BANNER)).isEqualTo("BULLETIN DE PAIE");
        assertThat(SchoolReportI18n.t("es-ES", SchoolReportI18n.Key.BANNER)).isEqualTo("INFORME MENSUAL");
    }
}
