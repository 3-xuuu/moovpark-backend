package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** TC-I-02: DM attachmentUrl must reject every spelling of an internal address. */
class MessageAttachmentUrlTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "http://169.254.169.254/latest/meta-data", "http://127.0.0.1/x", "http://localhost/x", "http://10.1.2.3/x",
            "http://192.168.0.1/x", "http://172.16.0.9/x", "http://0.0.0.0/x", "http://metadata.google.internal/x",
            "http://[::1]/x", "http://2130706433/x", "http://0x7f000001/x", "http://017700000001/x",
            "http://100.64.0.1/x", "http://[fe80::1]/x", "http://[::ffff:127.0.0.1]/x", "http://[::ffff:7f00:1]/x",
            "http://user@127.0.0.1:8080/x", "https://[fd00::1]:8443/x", "http://127.1/x"
    })
    void rejectsInternalForms(String url) {
        assertThatThrownBy(() -> MessageServiceImpl.assertSafeAttachment(url))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode())
                        .isIn("ATTACHMENT_URL_PRIVATE", "ATTACHMENT_URL_INVALID"));
    }

    @Test
    void rejectsAsPrivateWhenTheUriParserFindsAHost() {
        assertThatThrownBy(() -> MessageServiceImpl.assertSafeAttachment("http://[::1]/x"))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getErrorCode()).isEqualTo("ATTACHMENT_URL_PRIVATE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://cdn.example.org/a.png", "http://8.8.8.8/x", "http://100.63.0.1/x", "/uploads/chat/a.png",
            "https://storage.googleapis.com/bucket/a.pdf", "http://[2001:4860:4860::8888]/x"
    })
    void allowsPublicAndRelativeUrls(String url) {
        assertThatCode(() -> MessageServiceImpl.assertSafeAttachment(url)).doesNotThrowAnyException();
    }
}
