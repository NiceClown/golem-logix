package com.golemlogix.integration.botania;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure JUnit verification of {@link BotaniaCompat}'s zero-JAR reflective proxies against mock Botania interfaces. */
class BotaniaReflectiveProxyTest {

    interface MockSpark {
    }

    interface MockManaReceiver {
        Object getManaReceiverLevel();

        Object getManaReceiverPos();

        int getCurrentMana();

        boolean isFull();

        void receiveMana(int mana);

        boolean canReceiveManaFromBursts();

        boolean unknownFutureBooleanMethod();

        int unknownFutureIntMethod();
    }

    interface MockManaSparkAttachable {
        boolean canAttachSpark(Object stack);

        boolean canHaveAugment(Object augment);

        int getAvailableSpaceForMana();

        MockSpark getAttachedSpark();

        boolean areIncomingTransfersDone();

        void attachSpark(MockSpark spark);
    }

    private static final class FakeTarget implements BotaniaReflectiveProxies.ReceiverTarget {
        final Object level = "mock-level";
        final Object pos = "mock-pos";
        int mana;
        int maxMana = 10_000;
        boolean accepting = true;
        Object spark;

        @Override
        public Object manaReceiverLevel() {
            return level;
        }

        @Override
        public Object manaReceiverPos() {
            return pos;
        }

        @Override
        public int currentMana() {
            return mana;
        }

        @Override
        public boolean isFullForMana() {
            return !accepting || mana >= maxMana;
        }

        @Override
        public void receiveMana(int delta) {
            mana = (int) Math.clamp((long) mana + delta, 0L, maxMana);
        }

        @Override
        public boolean canReceiveManaFromBursts() {
            return accepting;
        }

        @Override
        public boolean canAttachSpark() {
            return accepting;
        }

        @Override
        public int availableSpaceForMana() {
            return isFullForMana() ? 0 : Math.max(0, maxMana - mana);
        }

        @Override
        public boolean areIncomingTransfersDone() {
            return isFullForMana();
        }

        @Override
        public Object findAttachedSparkEntity() {
            return spark;
        }
    }

    @Test
    void manaReceiverProxyDelegatesAllContractMethodsAndHandlesUnknownsSafely() {
        FakeTarget target = new FakeTarget();
        MockManaReceiver proxy = (MockManaReceiver) BotaniaReflectiveProxies.createManaReceiverProxy(MockManaReceiver.class, target);

        assertSame(target.level, proxy.getManaReceiverLevel());
        assertSame(target.pos, proxy.getManaReceiverPos());
        assertEquals(0, proxy.getCurrentMana());
        assertFalse(proxy.isFull());
        assertTrue(proxy.canReceiveManaFromBursts());

        proxy.receiveMana(640);
        assertEquals(640, proxy.getCurrentMana());
        assertFalse(proxy.isFull());

        proxy.receiveMana(20_000);
        assertEquals(10_000, proxy.getCurrentMana());
        assertTrue(proxy.isFull());

        // Safe defaults for hypothetical future Botania interface methods
        assertFalse(proxy.unknownFutureBooleanMethod());
        assertEquals(0, proxy.unknownFutureIntMethod());

        // Object contract
        assertEquals(proxy, proxy);
        assertNotEquals(proxy, new Object());
        assertTrue(proxy.toString().contains("mock-pos"));
    }

    @Test
    void sparkAttachableProxyDelegatesSpaceSparkEntityAndAugmentRules() {
        FakeTarget target = new FakeTarget();
        MockManaSparkAttachable proxy = (MockManaSparkAttachable) BotaniaReflectiveProxies.createSparkAttachableProxy(
                MockManaSparkAttachable.class, target);

        assertTrue(proxy.canAttachSpark("mana_spark"));
        assertFalse(proxy.canHaveAugment("recessive_augment"), "augments require ManaPool");
        assertEquals(10_000, proxy.getAvailableSpaceForMana());
        assertFalse(proxy.areIncomingTransfersDone());
        assertNull(proxy.getAttachedSpark());

        // Matching spark entity type is returned; mismatched type safely yields null
        MockSpark spark = new MockSpark() {
        };
        target.spark = spark;
        assertSame(spark, proxy.getAttachedSpark());
        target.spark = "not-a-spark";
        assertNull(proxy.getAttachedSpark());

        // Backpressure when paused/disabled
        target.mana = 2_500;
        assertEquals(7_500, proxy.getAvailableSpaceForMana());
        target.accepting = false;
        assertEquals(0, proxy.getAvailableSpaceForMana());
        assertTrue(proxy.areIncomingTransfersDone());
        assertFalse(proxy.canAttachSpark("mana_spark"));
        proxy.attachSpark(spark); // no-op must not throw
    }
}
