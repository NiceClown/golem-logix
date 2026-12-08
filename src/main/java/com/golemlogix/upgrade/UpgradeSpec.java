package com.golemlogix.upgrade;

/**
 * What a machine accepts: how many slots and which upgrades (and how many speed upgrades). Each slot is for one kind, in order: the
 * speed upgrades, then the Autocraft Module, the Redstone Module, the Fuzzy Card and the Plasma Temper. The speed upgrades have a slot
 * each, or with speedStacks all share one slot that holds them as a stack.
 */
public record UpgradeSpec(int slots, int maxSpeed, boolean crafting, boolean redstone, boolean fuzzy, boolean temper, boolean speedStacks) {
    public UpgradeSpec(int slots, int maxSpeed, boolean crafting, boolean redstone, boolean fuzzy, boolean temper) {
        this(slots, maxSpeed, crafting, redstone, fuzzy, temper, false);
    }

    public UpgradeSpec(int slots, int maxSpeed, boolean crafting, boolean redstone, boolean fuzzy) {
        this(slots, maxSpeed, crafting, redstone, fuzzy, false, false);
    }

    /** The most speed upgrades an import or export bus holds (see BusSpeed). */
    public static final int BUS_MAX_SPEED = 28;
    /** Import bus: one slot of speed upgrades, redstone and a Fuzzy Card. */
    public static final UpgradeSpec IMPORT_BUS = new UpgradeSpec(3, BUS_MAX_SPEED, false, true, true, false, true);
    /** Export bus: one slot of speed upgrades, autocraft, redstone and a Fuzzy Card. */
    public static final UpgradeSpec EXPORT_BUS = new UpgradeSpec(4, BUS_MAX_SPEED, true, true, true, false, true);
    /** Formation Bus: like the export bus, but it sets one block at a time, and four upgrades are all that can speed that up. */
    public static final UpgradeSpec FORMATION_BUS = new UpgradeSpec(4, 4, true, true, true, false, true);
    /**
     * Annihilation Bus: an Autocraft Module (it refills its tool slot from the network, and orders what the network lacks),
     * redstone, a Fuzzy Card and the Plasma Temper - its speed is its tool's (and the tool's enchantments).
     */
    public static final UpgradeSpec ANNIHILATION_BUS = new UpgradeSpec(4, 0, true, true, true, true);
    /** Interface: like the export bus, speed upgrades, stock autocraft, redstone and a Fuzzy Card. */
    public static final UpgradeSpec INTERFACE = new UpgradeSpec(7, 4, true, true, true);
    /** Cryo-Calculator: up to 4 Compressed Co-Processors (speed-up) and redstone. */
    public static final UpgradeSpec CALCULATOR = new UpgradeSpec(5, 4, false, true, false);
    /** Cryo-Mainframe: up to 6 Compressed Co-Processors (each with the mainframe multiplier, for all cores) and redstone. */
    public static final UpgradeSpec MAINFRAME = new UpgradeSpec(7, 6, false, true, false);
    /** Cryo-Distillation Tower: one slot of Compressed Co-Processors, each one distils faster (see its tank, too). */
    public static final UpgradeSpec DISTILLATION = new UpgradeSpec(1, BUS_MAX_SPEED, false, false, false, false, true);
    /** Essentia Cryo-Cauldron: one slot of up to 28 Compressed Co-Processors, each one speeds up reactions. */
    public static final UpgradeSpec ESSENTIA_CAULDRON = new UpgradeSpec(1, BUS_MAX_SPEED, false, false, false, false, true);
    /** Prometheus Cage: one slot of up to 28 Compressed Co-Processors scaling Spirit Gem Source rate and drain. */
    public static final UpgradeSpec PROMETHEUS_CAGE = new UpgradeSpec(1, BUS_MAX_SPEED, false, false, false, false, true);
    /** Ouija Board: up to 4 Compressed Co-Processors (speed-up) and a Redstone Module. */
    public static final UpgradeSpec OUIJA_BOARD = new UpgradeSpec(5, 4, false, true, false);
    /** Logical Mana Receiver (Botania): up to 4 Compressed Co-Processors (+30 Source/s each -> 150 Source/s) and a Redstone Module. */
    public static final UpgradeSpec LOGICAL_MANA_RECEIVER = new UpgradeSpec(5, 4, false, true, false);
    /** Cryo-Mixer: up to 4 Compressed Co-Processors (each one adds the base speed) and redstone. */
    public static final UpgradeSpec MIXER = new UpgradeSpec(5, 4, false, true, false);
    /** Periscope: redstone and a Fuzzy Card (for its filter). */
    public static final UpgradeSpec PERISCOPE = new UpgradeSpec(2, 0, false, true, true);
    /** Periscope and Pattern Provider: redstone only. */
    public static final UpgradeSpec REDSTONE_ONLY = new UpgradeSpec(1, 0, false, true, false);
    /** Stock Manometer: Autocraft Module (emit while craft running) and Fuzzy Card. */
    public static final UpgradeSpec MANOMETER = new UpgradeSpec(2, 0, true, false, true);
    /** Copper Reel Rewinder: one stackable slot of up to 28 Compressed Co-Processors and a Redstone Module. */
    public static final UpgradeSpec REEL_REWINDER = new UpgradeSpec(2, BUS_MAX_SPEED, false, true, false, false, true);

    private static final UpgradeType[] SINGLE_TYPES = {
            UpgradeType.CRAFTING, UpgradeType.REDSTONE, UpgradeType.FUZZY, UpgradeType.TEMPER
    };

    /** The kind of upgrade slot slot is for. */
    public UpgradeType typeAt(int slot) {
        if (slot < 0 || slot >= slots) {
            return null;
        }
        int k = slot;
        int speedSlots = speedStacks ? Math.min(1, maxSpeed) : maxSpeed;
        if (k < speedSlots) {
            return UpgradeType.SPEED;
        }
        k -= speedSlots;
        for (UpgradeType t : SINGLE_TYPES) {
            if (max(t) > 0 && k-- == 0) {
                return t;
            }
        }
        return null;
    }

    /** The first slot for this kind of upgrade (-1: none). */
    public int slotOf(UpgradeType type) {
        for (int i = 0; i < slots; i++) {
            if (typeAt(i) == type) {
                return i;
            }
        }
        return -1;
    }

    /** How many of this upgrade one slot holds. */
    public int perSlot(UpgradeType type) {
        return type == UpgradeType.SPEED && speedStacks ? maxSpeed : 1;
    }

    public int max(UpgradeType type) {
        return switch (type) {
            case SPEED -> maxSpeed;
            case CRAFTING -> crafting ? 1 : 0;
            case REDSTONE -> redstone ? 1 : 0;
            case FUZZY -> fuzzy ? 1 : 0;
            case TEMPER -> temper ? 1 : 0;
        };
    }
}
