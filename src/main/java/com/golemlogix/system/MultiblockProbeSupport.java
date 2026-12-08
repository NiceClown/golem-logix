package com.golemlogix.system;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Pure-JVM reflective probing, distance bounds, and fallback ranking logic used by {@link MultiblockTargetResolver}.
 */
public final class MultiblockProbeSupport {
    /** Maximum Euclidean distance (in blocks) allowed when following a reflected master/controller pointer. */
    public static final int MAX_MASTER_DISTANCE = 32;
    private static final long MAX_MASTER_DIST_SQR = (long) MAX_MASTER_DISTANCE * MAX_MASTER_DISTANCE;

    public static final String[] MASTER_METHOD_NAMES = {
            "getMasterPos",
            "getMainPos",
            "getControllerPos",
            "getCorePos",
            "getOriginPos",
            "masterPos",
            "controllerPos",
            "getMaster",
            "getController",
            "getCore",
            "master",
            "controller"
    };

    private static final ConcurrentHashMap<Class<?>, List<Method>> METHOD_CACHE = new ConcurrentHashMap<>();

    private MultiblockProbeSupport() {
    }

    /** Discovers and caches 0-arg public instance methods on {@code clazz} matching {@link #MASTER_METHOD_NAMES}. */
    public static List<Method> masterMethodsFor(Class<?> clazz, Class<?>... allowedReturnTypes) {
        return METHOD_CACHE.computeIfAbsent(clazz, c -> discoverMasterMethods(c, allowedReturnTypes));
    }

    private static List<Method> discoverMasterMethods(Class<?> clazz, Class<?>... allowedReturnTypes) {
        List<Method> found = new ArrayList<>();
        for (String name : MASTER_METHOD_NAMES) {
            try {
                Method method = clazz.getMethod(name);
                if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
                    continue;
                }
                if (!isAllowedReturnType(method.getReturnType(), allowedReturnTypes)) {
                    continue;
                }
                try {
                    method.trySetAccessible();
                } catch (Throwable ignored) {
                    // Public method on an accessible class remains invocable.
                }
                found.add(method);
            } catch (NoSuchMethodException ignored) {
                // Class does not declare this getter name.
            } catch (Throwable ignored) {
                // Guard against LinkageError / optional mod class loading failures.
            }
        }
        return found.isEmpty() ? List.of() : List.copyOf(found);
    }

    private static boolean isAllowedReturnType(Class<?> returnType, Class<?>[] allowedReturnTypes) {
        for (Class<?> allowed : allowedReturnTypes) {
            if (allowed.isAssignableFrom(returnType)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Invokes cached getter methods on {@code target} in priority order, catching any {@link Throwable} safely,
     * and returns the first non-null mapped result.
     */
    public static <T> T probeFirst(Object target, List<Method> methods, Function<Object, T> mapper) {
        if (target == null || methods.isEmpty()) {
            return null;
        }
        for (Method method : methods) {
            try {
                Object raw = method.invoke(target);
                if (raw != null) {
                    T mapped = mapper.apply(raw);
                    if (mapped != null) {
                        return mapped;
                    }
                }
            } catch (Throwable ignored) {
                // External mod getters may throw when unformed or invoked server-side; continue safely.
            }
        }
        return null;
    }

    /** Overflow-safe Euclidean distance check against {@value #MAX_MASTER_DISTANCE} blocks (and rejects identical coords). */
    public static boolean isValidMasterOffset(int ox, int oy, int oz, int mx, int my, int mz) {
        if (ox == mx && oy == my && oz == mz) {
            return false;
        }
        long dx = (long) mx - ox;
        long dy = (long) my - oy;
        long dz = (long) mz - oz;
        // Guard against dx*dx overflow when |dx| > 32
        if (Math.abs(dx) > MAX_MASTER_DISTANCE || Math.abs(dy) > MAX_MASTER_DISTANCE || Math.abs(dz) > MAX_MASTER_DISTANCE) {
            return false;
        }
        return dx * dx + dy * dy + dz * dz <= MAX_MASTER_DIST_SQR;
    }

    /** Deterministic Tier-3 fallback comparator: MenuProvider first, then smallest squared distance, then lexicographic (y,z,x). */
    public static boolean isBetterFallback(boolean isMenu, int distSq, int x, int y, int z,
                                           boolean bestIsMenu, int bestDistSq, int bx, int by, int bz,
                                           boolean hasBest) {
        if (!hasBest) {
            return true;
        }
        if (isMenu != bestIsMenu) {
            return isMenu;
        }
        if (distSq != bestDistSq) {
            return distSq < bestDistSq;
        }
        if (y != by) {
            return y < by;
        }
        if (z != bz) {
            return z < bz;
        }
        return x < bx;
    }
}
