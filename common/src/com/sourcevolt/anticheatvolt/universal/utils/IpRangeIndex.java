package com.sourcevolt.anticheatvolt.universal.utils;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Immutable-after-build IPv4/IPv6 CIDR index backed by merged address intervals.
 * It avoids a linear scan over tens of thousands of reputation networks.
 */
public final class IpRangeIndex {
    private static final BigInteger ONE = BigInteger.ONE;
    private final List<Range> pending = new ArrayList<>();
    private Range[] ranges = new Range[0];
    private boolean sealed;

    public void add(String cidr) {
        if (sealed) throw new IllegalStateException("Index is already sealed");
        if (cidr == null) return;
        String value = cidr.trim();
        if (value.isEmpty() || value.startsWith("#")) return;

        int slash = value.indexOf('/');
        String address = slash < 0 ? value : value.substring(0, slash).trim();
        String prefixText = slash < 0 ? null : value.substring(slash + 1).trim();
        InetAddress parsed = parseNumericAddress(address);
        int bitLength = parsed.getAddress().length * 8;
        int prefix = prefixText == null ? bitLength : Integer.parseInt(prefixText);
        if (prefix < 0 || prefix > bitLength) {
            throw new IllegalArgumentException("Invalid CIDR prefix: " + cidr);
        }

        BigInteger numeric = new BigInteger(1, parsed.getAddress());
        int hostBits = bitLength - prefix;
        BigInteger start = numeric.shiftRight(hostBits).shiftLeft(hostBits);
        BigInteger end = start.add(ONE.shiftLeft(hostBits).subtract(ONE));
        pending.add(new Range(bitLength, start, end));
    }

    public void addAll(Iterable<String> lines) {
        for (String line : lines) {
            if (line == null) continue;
            String value = line.trim();
            if (value.isEmpty() || value.startsWith("#")) continue;
            try {
                add(value);
            } catch (RuntimeException malformed) {
                // A bad row must not prevent the rest of a community feed from loading.
            }
        }
    }

    public int seal() {
        if (sealed) return ranges.length;
        pending.sort(Comparator.comparingInt((Range r) -> r.bits)
                .thenComparing(r -> r.start));
        List<Range> merged = new ArrayList<>(pending.size());
        for (Range current : pending) {
            if (!merged.isEmpty()) {
                Range previous = merged.get(merged.size() - 1);
                if (previous.bits == current.bits
                        && current.start.compareTo(previous.end.add(ONE)) <= 0) {
                    if (current.end.compareTo(previous.end) > 0) {
                        merged.set(merged.size() - 1,
                                new Range(previous.bits, previous.start, current.end));
                    }
                    continue;
                }
            }
            merged.add(current);
        }
        ranges = merged.toArray(new Range[0]);
        pending.clear();
        sealed = true;
        return ranges.length;
    }

    public boolean contains(String address) {
        if (!sealed) seal();
        InetAddress parsed;
        try {
            parsed = parseNumericAddress(address);
        } catch (RuntimeException invalid) {
            return false;
        }
        int bits = parsed.getAddress().length * 8;
        BigInteger value = new BigInteger(1, parsed.getAddress());
        int low = lowerBound(bits, value);
        return low < ranges.length && ranges[low].bits == bits
                && ranges[low].start.compareTo(value) <= 0
                && ranges[low].end.compareTo(value) >= 0;
    }

    public int size() {
        if (!sealed) seal();
        return ranges.length;
    }

    private int lowerBound(int bits, BigInteger value) {
        int low = 0, high = ranges.length;
        while (low < high) {
            int mid = (low + high) >>> 1;
            Range range = ranges[mid];
            int comparison = Integer.compare(range.bits, bits);
            if (comparison < 0 || (comparison == 0 && range.end.compareTo(value) < 0)) {
                low = mid + 1;
            } else {
                high = mid;
            }
        }
        return low;
    }

    private static InetAddress parseNumericAddress(String address) {
        if (address == null || address.isEmpty() || !address.matches("[0-9a-fA-F:.]+")
                || (address.indexOf(':') < 0 && count(address, '.') != 3)
                || (address.indexOf(':') >= 0 && address.indexOf('.') >= 0
                    && !address.regionMatches(true, 0, "::ffff:", 0, 7))) {
            throw new IllegalArgumentException("Not a numeric IP address");
        }
        try {
            return InetAddress.getByName(address);
        } catch (UnknownHostException failure) {
            throw new IllegalArgumentException("Invalid IP address", failure);
        }
    }

    private static int count(String value, char target) {
        int count = 0;
        for (int i = 0; i < value.length(); i++) if (value.charAt(i) == target) count++;
        return count;
    }

    private static final class Range {
        private final int bits;
        private final BigInteger start;
        private final BigInteger end;

        private Range(int bits, BigInteger start, BigInteger end) {
            this.bits = bits;
            this.start = start;
            this.end = end;
        }
    }
}
