package com.sourcevolt.anticheatvolt.api;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.sourcevolt.anticheatvolt.universal.Adapter;

/**
 * A concurrent map whose entries expire after the configured insertion/update
 * window. Expired values and their timestamps are both removed.
 *
 * <p>All mutating map operations and expiry sweeps share this instance's
 * monitor. This keeps the value and its expiry timestamp in one atomic
 * critical section, including operations such as compute, merge and replace.</p>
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
    public synchronized V computeIfAbsent(K key, Function<? super K, ? extends V> mappingFunction) {
        initialize();
        V value = super.computeIfAbsent(key, mappingFunction);
        if (value != null) {
            timeMap.putIfAbsent(key, System.currentTimeMillis());
        }
        return value;
    }

    @Override
    public synchronized V put(K key, V value) {
        initialize();
        V previous = super.put(key, value);
        timeMap.put(key, System.currentTimeMillis());
        return previous;
    }

    @Override
    public synchronized void putAll(Map<? extends K, ? extends V> values) {
        values.forEach(this::put);
    }

    @Override
    public synchronized V putIfAbsent(K key, V value) {
        initialize();
        V previous = super.putIfAbsent(key, value);
        if (previous == null) {
            timeMap.put(key, System.currentTimeMillis());
        }
        return previous;
    }

    @Override
    public synchronized V remove(Object key) {
        V previous = super.remove(key);
        timeMap.remove(key);
        return previous;
    }

    @Override
    public synchronized boolean remove(Object key, Object value) {
        boolean removed = super.remove(key, value);
        if (removed) {
            timeMap.remove(key);
        }
        return removed;
    }

    @Override
    public synchronized boolean replace(K key, V oldValue, V newValue) {
        initialize();
        boolean replaced = super.replace(key, oldValue, newValue);
        if (replaced) {
            timeMap.put(key, System.currentTimeMillis());
        }
        return replaced;
    }

    @Override
    public synchronized V replace(K key, V value) {
        initialize();
        V previous = super.replace(key, value);
        if (previous != null) {
            timeMap.put(key, System.currentTimeMillis());
        }
        return previous;
    }

    @Override
    public synchronized void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        initialize();
        super.replaceAll((key, value) -> {
            V replacement = function.apply(key, value);
            timeMap.put(key, System.currentTimeMillis());
            return replacement;
        });
    }

    @Override
    public synchronized V computeIfPresent(K key,
            BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        initialize();
        V value = super.computeIfPresent(key, remappingFunction);
        if (value == null) {
            timeMap.remove(key);
        } else {
            timeMap.put(key, System.currentTimeMillis());
        }
        return value;
    }

    @Override
    public synchronized V compute(K key, BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        initialize();
        V value = super.compute(key, remappingFunction);
        if (value == null) {
            timeMap.remove(key);
        } else {
            timeMap.put(key, System.currentTimeMillis());
        }
        return value;
    }

    @Override
    public synchronized V merge(K key, V value,
            BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        initialize();
        V merged = super.merge(key, value, remappingFunction);
        if (merged == null) {
            timeMap.remove(key);
        } else {
            timeMap.put(key, System.currentTimeMillis());
        }
        return merged;
    }

    @Override
    public synchronized void clear() {
        super.clear();
        timeMap.clear();
    }

    synchronized void cleanExpiredEntries(long currentTime) {
        for (K key : timeMap.keySet()) {
            Long recordedAt = timeMap.get(key);
            if (recordedAt == null || currentTime - recordedAt < expiryInMillis) {
                continue;
            }
            super.remove(key);
            timeMap.remove(key, recordedAt);
        }
        // Also remove timestamps left behind by externally removed values.
        timeMap.keySet().removeIf(key -> !super.containsKey(key));
    }

    class CleanerThread implements Runnable {
        @Override
        public void run() {
            cleanExpiredEntries(System.currentTimeMillis());
        }
    }
}
