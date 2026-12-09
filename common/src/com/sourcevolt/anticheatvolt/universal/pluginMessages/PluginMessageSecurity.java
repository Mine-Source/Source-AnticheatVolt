package com.sourcevolt.anticheatvolt.universal.pluginMessages;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Authenticates plugin messages exchanged between Paper backends and Velocity.
 * A shared secret must be configured independently on every participating
 * server and proxy. Player-originated plugin messages cannot forge this MAC.
 */
public final class PluginMessageSecurity {

    private static final byte[] MAGIC = new byte[] {'S', 'A', 'V', '1'};
    private static final int NONCE_LENGTH = 16;
    private static final int MAC_LENGTH = 32;
    private static final int HEADER_LENGTH = MAGIC.length + Long.BYTES + NONCE_LENGTH + Integer.BYTES;
    private static final int MAX_ENVELOPE_LENGTH = 1_048_576;
    private static final int MAX_PAYLOAD_LENGTH = MAX_ENVELOPE_LENGTH - HEADER_LENGTH - MAC_LENGTH;
    private static final long CLOCK_SKEW_MILLIS = 30_000L;
    private static final int MAX_REPLAY_ENTRIES = 65_536;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ConcurrentHashMap<String, Long> SEEN_NONCES = new ConcurrentHashMap<>();
    private static final AtomicLong VERIFY_COUNT = new AtomicLong();
    private static final Object REPLAY_LOCK = new Object();

    private PluginMessageSecurity() {
    }

    public static byte[] sign(byte[] payload, String secret) {
        if (payload == null || payload.length == 0 || payload.length > MAX_PAYLOAD_LENGTH) {
            throw new IllegalArgumentException("Invalid plugin message payload size");
        }
        byte[] key = validateSecret(secret);
        byte[] nonce = new byte[NONCE_LENGTH];
        RANDOM.nextBytes(nonce);

        ByteBuffer envelope = ByteBuffer.allocate(HEADER_LENGTH + payload.length + MAC_LENGTH);
        envelope.put(MAGIC);
        envelope.putLong(System.currentTimeMillis());
        envelope.put(nonce);
        envelope.putInt(payload.length);
        envelope.put(payload);
        byte[] authenticated = new byte[HEADER_LENGTH + payload.length];
        envelope.flip();
        envelope.get(authenticated);
        byte[] mac = hmac(key, authenticated);
        envelope.limit(envelope.capacity());
        envelope.position(authenticated.length);
        envelope.put(mac);
        return envelope.array();
    }

    /**
     * Returns the verified inner payload, or null if authentication, freshness,
     * bounds, or replay validation fails.
     */
    public static byte[] verify(byte[] envelope, String secret) {
        byte[] key;
        try {
            key = validateSecret(secret);
        } catch (IllegalArgumentException missingSecret) {
            return null;
        }
        if (envelope == null || envelope.length < HEADER_LENGTH + 1 + MAC_LENGTH
                || envelope.length > HEADER_LENGTH + MAX_PAYLOAD_LENGTH + MAC_LENGTH) {
            return null;
        }

        ByteBuffer input = ByteBuffer.wrap(envelope);
        for (byte expected : MAGIC) {
            if (input.get() != expected) {
                return null;
            }
        }
        long timestamp = input.getLong();
        long now = System.currentTimeMillis();
        if (timestamp < now - CLOCK_SKEW_MILLIS || timestamp > now + CLOCK_SKEW_MILLIS) {
            return null;
        }

        byte[] nonce = new byte[NONCE_LENGTH];
        input.get(nonce);
        int payloadLength = input.getInt();
        if (payloadLength <= 0 || payloadLength > MAX_PAYLOAD_LENGTH
                || envelope.length != HEADER_LENGTH + payloadLength + MAC_LENGTH) {
            return null;
        }

        int authenticatedLength = HEADER_LENGTH + payloadLength;
        byte[] authenticated = new byte[authenticatedLength];
        System.arraycopy(envelope, 0, authenticated, 0, authenticatedLength);
        byte[] expectedMac = hmac(key, authenticated);
        byte[] suppliedMac = new byte[MAC_LENGTH];
        System.arraycopy(envelope, authenticatedLength, suppliedMac, 0, MAC_LENGTH);
        if (!MessageDigest.isEqual(expectedMac, suppliedMac)) {
            return null;
        }

        String nonceKey = Base64.getEncoder().encodeToString(nonce);
        synchronized (REPLAY_LOCK) {
            if (SEEN_NONCES.size() >= MAX_REPLAY_ENTRIES) {
                purgeExpired(now);
                if (SEEN_NONCES.size() >= MAX_REPLAY_ENTRIES) {
                    return null;
                }
            }
            if (SEEN_NONCES.putIfAbsent(nonceKey, timestamp) != null) {
                return null;
            }
            if ((VERIFY_COUNT.incrementAndGet() & 255L) == 0L) {
                purgeExpired(now);
            }
        }

        byte[] payload = new byte[payloadLength];
        input.position(HEADER_LENGTH);
        input.get(payload);
        return payload;
    }

    private static void purgeExpired(long now) {
        long oldest = now - CLOCK_SKEW_MILLIS;
        SEEN_NONCES.entrySet().removeIf(entry -> entry.getValue() < oldest);
    }

    private static byte[] validateSecret(String secret) {
        if (secret == null) {
            throw new IllegalArgumentException("Plugin message secret is not configured");
        }
        byte[] key = secret.getBytes(StandardCharsets.UTF_8);
        if (key.length < 32) {
            throw new IllegalArgumentException("Plugin message secret must contain at least 32 UTF-8 bytes");
        }
        return key;
    }

    private static byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", failure);
        }
    }
}
