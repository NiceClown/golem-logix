package com.golemlogix.system;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Pure-Java in-memory endpoint index for {@link TelegraphLinks}: tracks live loaded telegraphs by persistent UUID
 * (so links survive ship/sub-level relocation without consulting world coordinates), preserves the original live host
 * against duplicate/cloned UUIDs, evicts entries when a level unloads, and retains a coordinate-keyed fallback index
 * for legacy link cards without a host UUID.
 */
final class TelegraphLinkIndex<T, P, L> {
    private final Comparator<P> posOrder;
    private final Predicate<T> isLive;
    private final Map<UUID, List<T>> hosts = new HashMap<>();
    private final IdentityHashMap<T, UUID> selfIdOf = new IdentityHashMap<>();
    private final IdentityHashMap<T, L> levelOf = new IdentityHashMap<>();
    private final Map<UUID, Set<T>> receiversByHost = new HashMap<>();
    private final IdentityHashMap<T, UUID> hostIdOf = new IdentityHashMap<>();
    private final Map<P, P> legacyHostOf = new HashMap<>();
    private final Map<P, Set<P>> legacyReceivers = new HashMap<>();
    private final IdentityHashMap<T, P> legacySelfPosOf = new IdentityHashMap<>();

    TelegraphLinkIndex(Comparator<P> posOrder, Predicate<T> isLive) {
        this.posOrder = posOrder;
        this.isLive = isLive;
    }

    /** Deterministic endpoint comparison with UUID tie-breaker when two sub-levels share dimension and local position. */
    static <P> int compareEndpoints(Comparator<P> posOrder, P posA, UUID idA, P posB, UUID idB) {
        int cmp = posOrder.compare(posA, posB);
        return cmp != 0 ? cmp : idA.compareTo(idB);
    }

    /** Status when a UUID-linked host is absent from the live index: HOST_MISSING if its recorded spot is loaded and empty. */
    static TelegraphLinks.Status missingOrUnloaded(boolean targetLevelExists, boolean targetLoaded, boolean liveHostAtTarget) {
        return targetLevelExists && targetLoaded && !liveHostAtTarget
                ? TelegraphLinks.Status.HOST_MISSING
                : TelegraphLinks.Status.HOST_UNLOADED;
    }

    void clear() {
        hosts.clear();
        selfIdOf.clear();
        levelOf.clear();
        receiversByHost.clear();
        hostIdOf.clear();
        legacyHostOf.clear();
        legacyReceivers.clear();
        legacySelfPosOf.clear();
    }

    void track(T endpoint, L level, UUID selfId, P selfPos, @Nullable UUID targetHostId, @Nullable P legacyTargetPos) {
        levelOf.put(endpoint, level);
        UUID prevSelf = selfIdOf.put(endpoint, selfId);
        if (prevSelf != null && !prevSelf.equals(selfId)) {
            removeHostEntry(prevSelf, endpoint);
        }
        addHostEntry(selfId, endpoint);

        UUID oldHostId = hostIdOf.get(endpoint);
        if (!Objects.equals(oldHostId, targetHostId)) {
            untrackUuidReceiver(endpoint);
            if (targetHostId != null) {
                hostIdOf.put(endpoint, targetHostId);
                receiversByHost.computeIfAbsent(targetHostId, k -> Collections.newSetFromMap(new IdentityHashMap<>()))
                        .add(endpoint);
            }
        }

        P desiredLegacyTarget = targetHostId == null ? legacyTargetPos : null;
        P prevPos = legacySelfPosOf.get(endpoint);
        P oldLegacyTarget = prevPos == null ? null : legacyHostOf.get(prevPos);
        if (desiredLegacyTarget == null) {
            untrackLegacyReceiver(endpoint);
        } else if (!Objects.equals(prevPos, selfPos) || !Objects.equals(oldLegacyTarget, desiredLegacyTarget)) {
            untrackLegacyReceiver(endpoint);
            legacySelfPosOf.put(endpoint, selfPos);
            legacyHostOf.put(selfPos, desiredLegacyTarget);
            legacyReceivers.computeIfAbsent(desiredLegacyTarget, h -> new TreeSet<>(posOrder)).add(selfPos);
        }
    }

    void untrack(T endpoint) {
        levelOf.remove(endpoint);
        UUID selfId = selfIdOf.remove(endpoint);
        if (selfId != null) {
            removeHostEntry(selfId, endpoint);
        }
        untrackUuidReceiver(endpoint);
        untrackLegacyReceiver(endpoint);
    }

    void evictLevel(@Nullable L unloadedLevel) {
        if (unloadedLevel == null || levelOf.isEmpty()) {
            return;
        }
        List<T> toRemove = null;
        for (Map.Entry<T, L> entry : levelOf.entrySet()) {
            if (entry.getValue() == unloadedLevel) {
                if (toRemove == null) {
                    toRemove = new ArrayList<>();
                }
                toRemove.add(entry.getKey());
            }
        }
        if (toRemove != null) {
            for (T endpoint : toRemove) {
                untrack(endpoint);
            }
        }
    }

    private void addHostEntry(UUID selfId, T endpoint) {
        List<T> list = hosts.computeIfAbsent(selfId, k -> new ArrayList<>(1));
        boolean present = false;
        List<T> stale = null;
        for (T existing : list) {
            if (existing == endpoint) {
                present = true;
            } else if (!isLive.test(existing)) {
                if (stale == null) {
                    stale = new ArrayList<>(1);
                }
                stale.add(existing);
            }
        }
        if (stale != null) {
            for (T dead : stale) {
                untrack(dead);
            }
            list = hosts.computeIfAbsent(selfId, k -> new ArrayList<>(1));
        }
        if (!present) {
            // Append after any existing live host so clones cannot hijack the original, while ship relocation promotes
            // the new copy cleanly once the old copy untracks.
            list.add(endpoint);
        }
    }

    private void removeHostEntry(UUID selfId, T endpoint) {
        List<T> list = hosts.get(selfId);
        if (list == null) {
            return;
        }
        // Identity removal so breaking a clone never orphans the original live host.
        list.removeIf(e -> e == endpoint);
        if (list.isEmpty()) {
            hosts.remove(selfId);
        }
    }

    private void untrackUuidReceiver(T endpoint) {
        UUID oldHostId = hostIdOf.remove(endpoint);
        if (oldHostId != null) {
            Set<T> set = receiversByHost.get(oldHostId);
            if (set != null) {
                set.remove(endpoint);
                if (set.isEmpty()) {
                    receiversByHost.remove(oldHostId);
                }
            }
        }
    }

    private void untrackLegacyReceiver(T endpoint) {
        P selfPos = legacySelfPosOf.remove(endpoint);
        if (selfPos == null) {
            return;
        }
        P old = legacyHostOf.remove(selfPos);
        if (old != null) {
            Set<P> set = legacyReceivers.get(old);
            if (set != null) {
                set.remove(selfPos);
                if (set.isEmpty()) {
                    legacyReceivers.remove(old);
                }
            }
        }
    }

    @Nullable
    T host(UUID hostId) {
        List<T> list = hosts.get(hostId);
        if (list == null) {
            return null;
        }
        for (T candidate : list) {
            if (isLive.test(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    List<T> uuidReceiversOf(UUID hostId) {
        Set<T> set = receiversByHost.get(hostId);
        return set == null || set.isEmpty() ? List.of() : new ArrayList<>(set);
    }

    List<P> legacyReceiversOf(P hostPos) {
        Set<P> set = legacyReceivers.get(hostPos);
        return set == null || set.isEmpty() ? List.of() : new ArrayList<>(set);
    }
}
