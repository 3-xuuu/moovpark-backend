package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** TC-I-02: every spelling of a private/loopback/link-local address must be recognised without any DNS lookup. */
class NetworkAddressGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "localhost", "LOCALHOST.", "app.localhost", "metadata.google.internal", "printer.local", "db.lan",
            "127.0.0.1", "127.1", "127.255.255.254", "0.0.0.0", "0", "10.0.0.5", "172.16.0.1", "172.31.255.255",
            "192.168.1.1", "169.254.169.254", "100.64.0.1", "100.127.255.255", "192.0.0.1", "198.18.0.1",
            "224.0.0.1", "255.255.255.255",
            "2130706433", "0x7f000001", "0x7f.0.0.1", "017700000001", "0177.0.0.1", "0xA9FEA9FE",
            "[::1]", "::1", "[::]", "[fe80::1]", "fe80::1%eth0", "[fc00::1]", "[fd12:3456::1]", "[fec0::1]", "[ff02::1]",
            "[::ffff:127.0.0.1]", "[::ffff:7f00:1]", "[::ffff:10.1.2.3]", "[::ffff:100.64.0.1]", "[::127.0.0.1]",
            "[64:ff9b::7f00:1]", "[0:0:0:0:0:0:0:1]"
    })
    void blocksInternalForms(String host) {
        assertThat(NetworkAddressGuard.isInternalHost(host)).as(host).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "example.com", "files.moovpark.com", "8.8.8.8", "1.1.1.1", "100.63.255.255", "100.128.0.1", "172.15.255.255",
            "172.32.0.1", "192.169.0.1", "169.253.1.1", "126.255.255.255", "[2001:4860:4860::8888]",
            "[::ffff:8.8.8.8]", "[2606:4700::1111]", "cdn1.example.org", "0x.example.com"
    })
    void allowsPublicHosts(String host) {
        assertThat(NetworkAddressGuard.isInternalHost(host)).as(host).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"[::1]", "2130706433", "0x7f000001", "100.64.0.1", "[fe80::1]", "[::ffff:127.0.0.1]"})
    void customDomainValidatorUsesTheSameCheck(String host) {
        assertThat(DomainValidator.validate(host)).as(host).isNotNull();
    }
}
