package com.golemlogix.system;

import com.golemlogix.blockentity.AtlasCoreBlockEntity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TelegraphLinkIndexTest {

    private static final class FakeTelegraph {
        final UUID id;
        final String pos;
        boolean live = true;

        FakeTelegraph(UUID id, String pos) {
            this.id = id;
            this.pos = pos;
        }
    }

    private static final class FakeCore {
        boolean live = true;
    }

    @Test
    void liveHostAndReceiverUuidRegistrationAndLegacyUpgrade() {
        TelegraphLinkIndex<FakeTelegraph, String, Object> index =
                new TelegraphLinkIndex<>(String::compareTo, t -> t.live);
        Object overworld = new Object();
        UUID hostId = UUID.randomUUID();
        UUID recvId = UUID.randomUUID();
        FakeTelegraph host = new FakeTelegraph(hostId, "overworld:0,64,0");
        FakeTelegraph receiver = new FakeTelegraph(recvId, "overworld:10,64,0");

        index.track(host, overworld, host.id, host.pos, null, null);
        index.track(receiver, overworld, receiver.id, receiver.pos, null, host.pos);

        assertSame(host, index.host(hostId));
        assertTrue(index.uuidReceiversOf(hostId).isEmpty());
        assertEquals(List.of(receiver.pos), index.legacyReceiversOf(host.pos));

        // Upgrading from a legacy GlobalPos card to a UUID card cleans up the legacy entry
        index.track(receiver, overworld, receiver.id, receiver.pos, hostId, null);
        assertTrue(index.legacyReceiversOf(host.pos).isEmpty());
        assertEquals(List.of(receiver), index.uuidReceiversOf(hostId));

        index.untrack(receiver);
        assertTrue(index.uuidReceiversOf(hostId).isEmpty());

        index.untrack(host);
        assertNull(index.host(hostId));
    }

    @Test
    void hostMissingVsHostUnloadedWhenHostIdPresent() {
        assertEquals(TelegraphLinks.Status.HOST_MISSING,
                TelegraphLinkIndex.missingOrUnloaded(true, true, false),
                "Loaded target spot with no matching live host must report HOST_MISSING");
        assertEquals(TelegraphLinks.Status.HOST_UNLOADED,
                TelegraphLinkIndex.missingOrUnloaded(true, false, false),
                "Unloaded target chunk must report HOST_UNLOADED");
        assertEquals(TelegraphLinks.Status.HOST_UNLOADED,
                TelegraphLinkIndex.missingOrUnloaded(false, false, false),
                "Missing/unloaded sub-level must report HOST_UNLOADED");
        assertEquals(TelegraphLinks.Status.HOST_UNLOADED,
                TelegraphLinkIndex.missingOrUnloaded(true, true, true),
                "Present live host at target must not report HOST_MISSING");
    }

    @Test
    void levelUnloadEvictsUnloadedLevelWithoutTouchingOtherLevels() {
        TelegraphLinkIndex<FakeTelegraph, String, Object> index =
                new TelegraphLinkIndex<>(String::compareTo, t -> t.live);
        Object levelA = new Object();
        Object levelB = new Object();

        UUID hostAId = UUID.randomUUID();
        UUID hostBId = UUID.randomUUID();
        FakeTelegraph hostA = new FakeTelegraph(hostAId, "sublevelA:0,64,0");
        FakeTelegraph recvA = new FakeTelegraph(UUID.randomUUID(), "sublevelA:5,64,0");
        FakeTelegraph legacyRecvA = new FakeTelegraph(UUID.randomUUID(), "sublevelA:9,64,0");
        FakeTelegraph hostB = new FakeTelegraph(hostBId, "overworld:0,64,0");
        FakeTelegraph recvB = new FakeTelegraph(UUID.randomUUID(), "overworld:8,64,0");

        index.track(hostA, levelA, hostAId, hostA.pos, null, null);
        index.track(recvA, levelA, recvA.id, recvA.pos, hostBId, null);
        index.track(legacyRecvA, levelA, legacyRecvA.id, legacyRecvA.pos, null, hostB.pos);
        index.track(hostB, levelB, hostBId, hostB.pos, null, null);
        index.track(recvB, levelB, recvB.id, recvB.pos, hostBId, null);

        // Simulating LevelEvent.Unload on levelA evicts every host, UUID receiver, and legacy receiver from levelA
        index.evictLevel(levelA);

        assertNull(index.host(hostAId));
        assertSame(hostB, index.host(hostBId));
        assertEquals(List.of(recvB), index.uuidReceiversOf(hostBId));
        assertTrue(index.legacyReceiversOf(hostB.pos).isEmpty());
    }

    @Test
    void cloneUuidDoesNotHijackOrOrphanOriginalAndRelocationStillPromotes() {
        TelegraphLinkIndex<FakeTelegraph, String, Object> index =
                new TelegraphLinkIndex<>(String::compareTo, t -> t.live);
        Object overworld = new Object();
        Object shipLevel = new Object();
        UUID hostId = UUID.randomUUID();

        FakeTelegraph original = new FakeTelegraph(hostId, "overworld:0,64,0");
        FakeTelegraph clone = new FakeTelegraph(hostId, "overworld:40,64,0");

        index.track(original, overworld, hostId, original.pos, null, null);
        index.track(clone, overworld, hostId, clone.pos, null, null);

        assertSame(original, index.host(hostId), "Live clone must not hijack original live host");

        // Breaking the clone must not orphan the original live host
        index.untrack(clone);
        assertSame(original, index.host(hostId), "Breaking clone must leave original live host indexed");

        // Ship relocation where moved copy loads BEFORE original unloads promotes the moved copy once original untracks
        FakeTelegraph moved = new FakeTelegraph(hostId, "sublevel:10000,80,10000");
        index.track(moved, shipLevel, hostId, moved.pos, null, null);
        index.untrack(original);
        assertSame(moved, index.host(hostId), "Original unloading must promote relocated host");

        // Stale/unloaded host (without untrack) is not returned as live
        moved.live = false;
        assertNull(index.host(hostId));
    }

    @Test
    void tieBreakerCountsMutualLinkExactlyOnceWhenShipsShareDimensionAndLocalPos() {
        String sharedPos = "minecraft:overworld:10,64,10";
        UUID small = new UUID(0L, 1L);
        UUID large = new UUID(0L, 2L);

        int ab = TelegraphLinkIndex.compareEndpoints(String::compareTo, sharedPos, small, sharedPos, large);
        int ba = TelegraphLinkIndex.compareEndpoints(String::compareTo, sharedPos, large, sharedPos, small);

        assertTrue(ab < 0);
        assertTrue(ba > 0);
        // Mutual link counting rule: countLink = (compareEndpoints(self, host) < 0)
        int counted = (ab < 0 ? 1 : 0) + (ba < 0 ? 1 : 0);
        assertEquals(1, counted, "Mutual link across ships with identical local BlockPos must be counted once");

        // Distinct positions still sort primarily by position
        assertTrue(TelegraphLinkIndex.compareEndpoints(String::compareTo, "a:0,0,0", large, "b:0,0,0", small) < 0);
        assertFalse(TelegraphLinkIndex.compareEndpoints(String::compareTo, "b:0,0,0", small, "a:0,0,0", large) < 0);
    }

    @Test
    void atlasCoreLiveRegistryPreventsCloneHijackLevelLeakAndStaleUuidLeak() {
        AtlasCoreBlockEntity.LiveRegistry<FakeCore, Object> registry =
                new AtlasCoreBlockEntity.LiveRegistry<>(c -> c.live);
        Object overworld = new Object();
        Object shipLevel = new Object();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        FakeCore orig = new FakeCore();
        FakeCore clone = new FakeCore();
        registry.track(orig, overworld, id1);
        registry.track(clone, overworld, id1);
        assertSame(orig, registry.findLive(id1), "Clone core must not hijack live original");

        registry.untrack(clone);
        assertSame(orig, registry.findLive(id1), "Removing clone core must not orphan original");

        // Re-tracking under a new UUID (e.g. /data merge) evicts the old UUID
        registry.track(orig, overworld, id2);
        assertNull(registry.findLive(id1));
        assertSame(orig, registry.findLive(id2));

        // Relocating to a ship sub-level and unloading the old level promotes the ship core without leaking
        FakeCore shipCore = new FakeCore();
        registry.track(shipCore, shipLevel, id2);
        registry.evictLevel(overworld);
        assertSame(shipCore, registry.findLive(id2));

        registry.evictLevel(shipLevel);
        assertNull(registry.findLive(id2));
    }
}
