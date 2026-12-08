package com.golemlogix.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

/**
 * Pure-Java bounded TTL tracker for active client world pings (up to {@link #MAX_PINGS}, auto-expiring after
 * {@link #DURATION_TICKS} ticks / 15 seconds, and clearing on dimension switch).
 */
public final class WorldPingTracker<D, K, L> {
    public static final int DURATION_TICKS = 300;
    public static final int MAX_PINGS = 16;

    public record Entry<D, K, L>(D dimension, K key, L label, long createdTick, long expiresTick) {
        public boolean isExpired(long currentTick) {
            return currentTick >= expiresTick;
        }
    }

    private final LinkedHashMap<K, Entry<D, K, L>> entries = new LinkedHashMap<>();
    private D lastDimension;

    public synchronized void add(D dimension, K key, L label, long currentTick) {
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(key, "key");
        entries.remove(key);
        while (entries.size() >= MAX_PINGS) {
            Iterator<K> it = entries.keySet().iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            } else {
                break;
            }
        }
        entries.put(key, new Entry<>(dimension, key, label, currentTick, currentTick + DURATION_TICKS));
        lastDimension = dimension;
    }

    public synchronized void tick(D dimension, long currentTick) {
        if (lastDimension != null && !lastDimension.equals(dimension)) {
            entries.clear();
        }
        lastDimension = dimension;
        entries.values().removeIf(e -> e.isExpired(currentTick) || !e.dimension().equals(dimension));
    }

    public synchronized boolean contains(K key) {
        return entries.containsKey(key);
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized List<Entry<D, K, L>> snapshot(D dimension, long currentTick) {
        if (entries.isEmpty()) {
            return List.of();
        }
        List<Entry<D, K, L>> out = new ArrayList<>(entries.size());
        for (Entry<D, K, L> e : entries.values()) {
            if (!e.isExpired(currentTick) && e.dimension().equals(dimension)) {
                out.add(e);
            }
        }
        return out;
    }

    public synchronized void clear() {
        entries.clear();
        lastDimension = null;
    }
}
