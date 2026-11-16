package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DomainValidatorTest {

    @Test
    void acceptsOrdinaryPublicDomains() {
        for (String ok : new String[]{"kidsacademy.com", "https://www.Little-Stars.vn/", "lop-hoc.co.uk", "trung-tam.edu.vn",
                "bücher.de".replace("ü", "u"), "xn--bcher-kva.example.org"}) {
            assertThat(DomainValidator.validate(ok)).as(ok).isNull();
        }
    }

    @Test
    void rejectsIpAddresses() {
        for (String bad : new String[]{"169.254.169.254", "10.0.0.5", "127.0.0.1", "192.168.1.1", "1.2.3.4"}) {
            assertThat(DomainValidator.validate(bad)).as(bad).isNotNull();
        }
    }

    @Test
    void rejectsInternalAndReservedSuffixes() {
        for (String bad : new String[]{"moovpark-db.internal", "printer.local", "app.localhost", "nas.lan", "x.intranet",
                "a.corp", "router.home", "foo.test", "foo.invalid", "foo.example", "hidden.onion", "x.in-addr.arpa"}) {
            assertThat(DomainValidator.validate(bad)).as(bad).isNotNull();
        }
    }

    @Test
    void stillEnforcesTheExistingRules() {
        assertThat(DomainValidator.validate("localhost")).isNotNull();            // thiếu TLD
        assertThat(DomainValidator.validate("a..com")).isNotNull();
        assertThat(DomainValidator.validate("-bad-.com")).isNotNull();
        assertThat(DomainValidator.validate("shop.moovpark.com")).isNotNull();    // domain nền tảng
        assertThat(DomainValidator.validate("myapp.vercel.app")).isNotNull();
    }
}
