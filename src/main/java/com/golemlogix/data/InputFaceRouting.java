package com.golemlogix.data;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java per-input face-routing helpers shared by {@link PatternData}, {@link com.golemlogix.menu.DiamondCardMenu},
 * and {@link com.golemlogix.items.DiamondPunchCardItem}, allowing direct JUnit verification without Minecraft registries.
 */
public final class InputFaceRouting {
    /** Canonical cycle order of serialized face names: Default ("") -> up -> down -> north -> south -> east -> west. */
    public static final String[] CYCLE_NAMES = {
            "", "up", "down", "north", "south", "east", "west"
    };

    private InputFaceRouting() {
    }

    /** Normalizes a serialized face name to "" (Default) or one of "down"/"up"/"north"/"south"/"west"/"east". */
    public static String normalizeName(@Nullable String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        for (int i = 1; i < CYCLE_NAMES.length; i++) {
            if (CYCLE_NAMES[i].equals(lower)) {
                return CYCLE_NAMES[i];
            }
        }
        return "";
    }

    /** Maps a face name to its index in {@link #CYCLE_NAMES} (0 = Default). */
    public static int nameToCycleIndex(@Nullable String name) {
        String norm = normalizeName(name);
        for (int i = 0; i < CYCLE_NAMES.length; i++) {
            if (CYCLE_NAMES[i].equals(norm)) {
                return i;
            }
        }
        return 0;
    }

    /** Maps a cycle index back to its canonical face name ("" for 0 or out-of-range). */
    public static String cycleIndexToName(int index) {
        return index > 0 && index < CYCLE_NAMES.length ? CYCLE_NAMES[index] : "";
    }

    /** Steps a face name forward (+1) or backward (-1) with wrap-around across all 7 states. */
    public static String cycleName(@Nullable String current, int delta) {
        int next = Math.floorMod(nameToCycleIndex(current) + delta, CYCLE_NAMES.length);
        return CYCLE_NAMES[next];
    }

    /** Short GUI badge code for a serialized face name (AUTO, UP, DN, N, S, E, W). */
    public static String badgeForName(@Nullable String name) {
        return switch (normalizeName(name)) {
            case "up" -> "UP";
            case "down" -> "DN";
            case "north" -> "N";
            case "south" -> "S";
            case "east" -> "E";
            case "west" -> "W";
            default -> "AUTO";
        };
    }

    /**
     * Normalizes per-slot face overrides against active input slots.
     * Returns an empty list for non-processing modes or when every slot uses Default ("").
     */
    public static List<String> normalizeFaceList(boolean processingMode, boolean[] nonEmptySlots, @Nullable List<String> raw) {
        if (!processingMode || raw == null || raw.isEmpty() || nonEmptySlots.length == 0) {
            return List.of();
        }
        List<String> out = new ArrayList<>(nonEmptySlots.length);
        boolean any = false;
        for (int i = 0; i < nonEmptySlots.length; i++) {
            String s = (nonEmptySlots[i] && i < raw.size()) ? normalizeName(raw.get(i)) : "";
            if (!s.isEmpty()) {
                any = true;
            }
            out.add(s);
        }
        return any ? List.copyOf(out) : List.of();
    }

    /** Returns an updated normalized face list with {@code slot} set to {@code faceName} ("" or null = Default). */
    public static List<String> withFaceAt(boolean processingMode, boolean[] nonEmptySlots,
                                          @Nullable List<String> current, int slot, @Nullable String faceName) {
        if (!processingMode || slot < 0 || slot >= nonEmptySlots.length || !nonEmptySlots[slot]) {
            return normalizeFaceList(processingMode, nonEmptySlots, current);
        }
        List<String> next = new ArrayList<>(nonEmptySlots.length);
        for (int i = 0; i < nonEmptySlots.length; i++) {
            next.add(current != null && i < current.size() ? current.get(i) : "");
        }
        next.set(slot, normalizeName(faceName));
        return normalizeFaceList(true, nonEmptySlots, next);
    }
}
