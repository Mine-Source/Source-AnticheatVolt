package com.sourcevolt.anticheatvolt.api;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import com.sourcevolt.anticheatvolt.universal.Adapter;

/**
 * A concurrent map whose entries expire after the configured insertion/update
 * window. Expired values and their timestamps are both removed.
 *
 * @param <K> key type
 * @param <V> value type
 */
public class TimedHashMap<K, V> extends ConcurrentHashMap<K, V> {

    private static final long serialVersionUID = 1L;

    private final Map<K, Long> timeMap = new ConcurrentHashMap<>();
    private final long expiryInMillis;
    private final AtomicBoolean cleanerStarted = new AtomicBoolean();

    public TimedHashMap() {
        this(1000);
    }

    public TimedHashMap(long expiryInMillis) {
        if (expiryInMillis <= 0) {
            throw new IllegalArgumentException("Expiry must be positive");
        }
        this.expiryInMillis = expiryInMillis;
        initialize();
    }

    private void initialize() {
        if (!cleanerStarted.compareAndSet(false, true)) {
            return;
        }
        Adapter adapter = Adapter.getAdapter();
        if (adapter == null || adapter.getScheduler() == null) {
            // Unit tests and early bootstrap may construct a map before the
            // platform adapter exists. A later mutation retries startup.
            cleanerStarted.set(false);
            return;
        }
        adapter.getScheduler().runRepeatingAsync(new CleanerThread(),
                Duration.ofMillis(expiryInMillis), Duration.ofMillis(expiryInMillis), "clear-map");
    }

    @Override
    public V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
        initialize();
        return super.computeIfAbsent(key, candidate -> {
            V value = mappingFunction.apply(candidate);
            if (value != null) {
                timeMap.put(candidate, System.currentTimeMillis());
            }
            return value;
        });
    }

    @Override
    public V put(K key, V value) {
        initialize();
        // Publish the fresh timestamp first so a concurrent cleaner cannot
        // expire a value that is currently being replaced.
        timeMap.put(key, System.currentTimeMillis());
        return super.put(key, value);
    }

    @Override
    public void putAll(Map<? extends K, ? extends V> values) {
        values.forEach(this::put);
    }

    @Override
    public V putIfAbsent(K key, V value) {
        initialize();
        long now = System.currentTimeMillis();
        timeMap.putIfAbsent(key, now);
        V existing = super.putIfAbsent(key, value);
        if (existing != null) {
            timeMap.remove(key, now);
            timeMap.putIfAbsent(key, System.currentTimeMillis());
        }
        return existing;
    }

    @Override
    public V remove(Object key) {
        timeMap.remove(key);
        return super.remove(key);
    }

    @Override
    public boolean remove(Object key, Object value) {
        boolean removed = super.remove(key, value);
        if (removed) {
            timeMap.remove(key);
        }
        return removed;
    }

    @Override
    public void clear() {
        super.clear();
        timeMap.clear();
    }

    void cleanExpiredEntries(long currentTime) {
        for (K key : timeMap.keySet()) {
            Long recordedAt = timeMap.get(key);
            if (recordedAt == null || currentTime - recordedAt < expiryInMillis) {
                continue;
            }
            // computeIfPresent serializes expiry with concurrent put operations
            // for this key. A newer timestamp wins and preserves the value.
            super.computeIfPresent(key, (candidate, value) -> {
                Long latest = timeMap.get(candidate);
                if (latest != null && latest.longValue() == recordedAt.longValue()
                        && currentTime - latest >= expiryInMillis) {
                    timeMap.remove(candidate, latest);
                    return null;
                }
                return value;
            });
            if (!containsKey(key)) {
                timeMap.remove(key, recordedAt);
            }
        }
    }

    class CleanerThread implements Runnable {
        @Override
        public void run() {
            cleanExpiredEntries(System.currentTimeMillis());
        }
    }
}
