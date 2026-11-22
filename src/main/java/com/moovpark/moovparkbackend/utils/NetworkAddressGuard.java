package com.moovpark.moovparkbackend.utils;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * TC-I-02: one check for "this host must never point at our own network", shared by the DM attachment URL check and the
 * custom-domain check. It recognises every spelling of an address (decimal, hex and octal IPv4, short forms such as
 * {@code 127.1}, IPv6 incl. IPv4-mapped and NAT64) by parsing it ourselves, so no DNS lookup ever happens.
 * Names that merely resolve to a private address (rebinding) need a resolver and are out of scope here.
 */
public final class NetworkAddressGuard {

    /** Names and suffixes that are never public: loopback, internal networks, RFC 2606/6761/6762 and Tor. */
    private static final Set<String> RESERVED_SUFFIXES = Set.of(
            "localhost", "internal", "local", "localdomain", "lan", "intranet", "corp", "home", "private",
            "test", "invalid", "example", "onion", "arpa");

    private static final Pattern IPV6_CHARS = Pattern.compile("^[0-9a-f:.]+$");

    private NetworkAddressGuard() { /* utility */ }

    /** True for a reserved name or any private, loopback, link-local, CGNAT, multicast or unspecified address. */
    public static boolean isInternalHost(String rawHost) {
        if (rawHost == null) return true;
        String host = rawHost.trim().toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
        int zone = host.indexOf('%');
        if (zone >= 0) host = host.substring(0, zone);
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.isEmpty()) return true;

        if (host.indexOf(':') >= 0) return isInternalIpv6(host);

        long v4 = parseIpv4(host);
        if (v4 >= 0) return isInternalIpv4(v4);

        String last = host.substring(host.lastIndexOf('.') + 1);
        return RESERVED_SUFFIXES.contains(last);
    }

    /** inet_aton rules: 1..4 parts, each decimal, 0x hex or 0 octal; the last part fills the remaining bytes. -1 = not an IPv4. */
    static long parseIpv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length > 4) return -1;
        long[] n = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            n[i] = parsePart(parts[i]);
            if (n[i] < 0) return -1;
        }
        long value = 0;
        for (int i = 0; i < parts.length - 1; i++) {
            if (n[i] > 255) return -1;
            value |= n[i] << (8 * (3 - i));
        }
        long last = n[parts.length - 1];
        long max = (1L << (8 * (4 - (parts.length - 1)))) - 1;
        if (last > max) return -1;
        return value | last;
    }

    private static long parsePart(String part) {
        if (part.isEmpty()) return -1;
        try {
            if (part.startsWith("0x")) {
                String hex = part.substring(2);
                return hex.isEmpty() ? 0 : parseBounded(hex, 16);
            }
            if (part.length() > 1 && part.startsWith("0")) return parseBounded(part.substring(1), 8);
            return parseBounded(part, 10);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static long parseBounded(String digits, int radix) {
        if (digits.length() > 12) return -1;
        return Long.parseLong(digits, radix);
    }

    private static boolean isInternalIpv4(long ip) {
        int a = (int) (ip >> 24) & 0xff;
        int b = (int) (ip >> 16) & 0xff;
        int c = (int) (ip >> 8) & 0xff;
        if (a == 0 || a == 10 || a == 127) return true;               // this-network, private, loopback
        if (a == 100 && b >= 64 && b <= 127) return true;             // 100.64.0.0/10 carrier-grade NAT
        if (a == 169 && b == 254) return true;                        // link-local, cloud metadata
        if (a == 172 && b >= 16 && b <= 31) return true;
        if (a == 192 && b == 168) return true;
        if (a == 192 && b == 0 && c == 0) return true;                // 192.0.0.0/24 IETF protocol assignments
        if (a == 198 && (b == 18 || b == 19)) return true;            // benchmarking
        return a >= 224;                                              // multicast, reserved, broadcast
    }

    private static boolean isInternalIpv6(String host) {
        if (!IPV6_CHARS.matcher(host).matches()) return true;         // not a well-formed literal: refuse
        byte[] bytes;
        try {
            InetAddress address = InetAddress.getByName(host);        // a literal, never a DNS lookup
            bytes = address.getAddress();
            if (!(address instanceof Inet6Address)) return isInternalIpv4(toLong(bytes)); // IPv4-mapped ::ffff:a.b.c.d
        } catch (UnknownHostException e) {
            return true;
        }
        boolean zeroPrefix = true;                                     // ::, ::1, IPv4-compatible ::a.b.c.d
        for (int i = 0; i < 12; i++) if (bytes[i] != 0) { zeroPrefix = false; break; }
        if (zeroPrefix) return true;
        if ((bytes[0] & 0xff) == 0xfe && (bytes[1] & 0xc0) == 0x80) return true;   // fe80::/10 link-local
        if ((bytes[0] & 0xff) == 0xfe && (bytes[1] & 0xc0) == 0xc0) return true;   // fec0::/10 site-local
        if ((bytes[0] & 0xfe) == 0xfc) return true;                                // fc00::/7 unique local
        if ((bytes[0] & 0xff) == 0xff) return true;                                // ff00::/8 multicast
        boolean nat64 = (bytes[0] & 0xff) == 0x00 && (bytes[1] & 0xff) == 0x64 && (bytes[2] & 0xff) == 0xff
                && (bytes[3] & 0xff) == 0x9b;
        for (int i = 4; nat64 && i < 12; i++) if (bytes[i] != 0) nat64 = false;
        return nat64 && isInternalIpv4(toLong(new byte[]{bytes[12], bytes[13], bytes[14], bytes[15]})); // 64:ff9b::/96
    }

    private static long toLong(byte[] ipv4) {
        return ((ipv4[0] & 0xffL) << 24) | ((ipv4[1] & 0xffL) << 16) | ((ipv4[2] & 0xffL) << 8) | (ipv4[3] & 0xffL);
    }
}
