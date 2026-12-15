package com.sourcevolt.anticheatvolt.universal.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class IpRangeIndexTest {

    @Test
    void matchesIpv4NetworksAndSingleAddresses() {
        IpRangeIndex index = new IpRangeIndex();
        index.add("203.0.113.0/24");
        index.add("198.51.100.7");
        index.seal();

        assertTrue(index.contains("203.0.113.1"));
        assertTrue(index.contains("203.0.113.255"));
        assertTrue(index.contains("198.51.100.7"));
        assertFalse(index.contains("203.0.114.1"));
        assertFalse(index.contains("198.51.100.8"));
    }

    @Test
    void matchesIpv6NetworksWithoutMatchingIpv4() {
        IpRangeIndex index = new IpRangeIndex();
        index.add("2001:db8:abcd::/48");
        index.seal();

        assertTrue(index.contains("2001:db8:abcd:1::1"));
        assertFalse(index.contains("2001:db8:abce::1"));
        assertFalse(index.contains("203.0.113.1"));
    }

    @Test
    void mergesOverlappingAndAdjacentRanges() {
        IpRangeIndex index = new IpRangeIndex();
        index.addAll(Arrays.asList("192.0.2.0/25", "192.0.2.128/25", "192.0.2.64/26"));
        assertEquals(1, index.seal());
        assertTrue(index.contains("192.0.2.255"));
    }

    @Test
    void ignoresMalformedFeedRowsButRejectsInvalidDirectEntries() {
        IpRangeIndex index = new IpRangeIndex();
        index.addAll(Arrays.asList("# comment", "", "192.0.2.0/24", "not-an-ip", "192.0.2.1/99"));
        assertEquals(1, index.seal());
        assertTrue(index.contains("192.0.2.20"));
        assertFalse(index.contains("192.0.3.20"));
        assertThrows(IllegalArgumentException.class, () -> {
            IpRangeIndex another = new IpRangeIndex();
            another.add("example.com");
        });
    }

    @Test
    void supportsDefaultRoutesAndMaximumPrefixLengths() {
        IpRangeIndex ipv4 = new IpRangeIndex();
        ipv4.add("0.0.0.0/0");
        ipv4.seal();
        assertTrue(ipv4.contains("192.0.2.1"));
        assertTrue(ipv4.contains("255.255.255.255"));

        IpRangeIndex ipv6 = new IpRangeIndex();
        ipv6.add("::/0");
        ipv6.seal();
        assertTrue(ipv6.contains("2001:db8::1"));

        IpRangeIndex single = new IpRangeIndex();
        single.add("2001:db8::1/128");
        single.seal();
        assertTrue(single.contains("2001:db8::1"));
        assertFalse(single.contains("2001:db8::2"));
    }

    @Test
    void rejectsMalformedNumericAddressesAndPrefixesWithoutDnsLookup() {
        IpRangeIndex index = new IpRangeIndex();
        assertThrows(IllegalArgumentException.class, () -> index.add("999.1.1.1/24"));
        assertThrows(IllegalArgumentException.class, () -> index.add("2001:db8:::1/64"));
        assertThrows(NumberFormatException.class, () -> index.add("192.0.2.1/not-a-prefix"));
        assertThrows(IllegalArgumentException.class, () -> index.add("example.invalid/32"));
    }

    @Test
    void rejectsMutationAfterSeal() {
        IpRangeIndex index = new IpRangeIndex();
        index.add("192.0.2.0/24");
        index.seal();
        assertThrows(IllegalStateException.class, () -> index.add("198.51.100.0/24"));
    }
}
