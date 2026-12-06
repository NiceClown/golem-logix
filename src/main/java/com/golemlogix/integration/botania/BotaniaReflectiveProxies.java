package com.golemlogix.integration.botania;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Pure-Java dynamic {@link Proxy} factory for Botania's {@code ManaReceiver} and {@code ManaSparkAttachable}
 * interfaces (zero Minecraft/NeoForge/Botania imports so it is directly unit-testable on plain JVM).
 */
public final class BotaniaReflectiveProxies {
    private BotaniaReflectiveProxies() {
    }

    /** Narrow adapter target implemented by {@code LogicalManaReceiverBlockEntity} and mockable in JUnit. */
    public interface ReceiverTarget {
        Object manaReceiverLevel();

        Object manaReceiverPos();

        int currentMana();

        boolean isFullForMana();

        void receiveMana(int mana);

        boolean canReceiveManaFromBursts();

        boolean canAttachSpark();

        int availableSpaceForMana();

        boolean areIncomingTransfersDone();

        Object findAttachedSparkEntity();
    }

    /** Creates a {@link Proxy} implementing Botania's {@code ManaReceiver} contract. */
    public static Object createManaReceiverProxy(Class<?> manaReceiverInterface, ReceiverTarget target) {
        return Proxy.newProxyInstance(
                manaReceiverInterface.getClassLoader(),
                new Class<?>[]{manaReceiverInterface},
                new ManaReceiverHandler(target));
    }

    /** Creates a {@link Proxy} implementing Botania's {@code ManaSparkAttachable} contract. */
    public static Object createSparkAttachableProxy(Class<?> sparkAttachableInterface, ReceiverTarget target) {
        return Proxy.newProxyInstance(
                sparkAttachableInterface.getClassLoader(),
                new Class<?>[]{sparkAttachableInterface},
                new SparkAttachableHandler(target));
    }

    private static Object handleObjectMethod(Object proxy, Method method, Object[] args, String label, ReceiverTarget target) {
        return switch (method.getName()) {
            case "equals" -> args != null && args.length == 1 && proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> label + "[" + target.manaReceiverPos() + "]";
            default -> defaultReturn(method.getReturnType());
        };
    }

    private static Object defaultReturn(Class<?> returnType) {
        if (!returnType.isPrimitive() || returnType == void.class) {
            return null;
        }
        if (returnType == boolean.class) {
            return Boolean.FALSE;
        }
        if (returnType == int.class) {
            return 0;
        }
        if (returnType == long.class) {
            return 0L;
        }
        if (returnType == float.class) {
            return 0.0f;
        }
        if (returnType == double.class) {
            return 0.0d;
        }
        if (returnType == short.class) {
            return (short) 0;
        }
        if (returnType == byte.class) {
            return (byte) 0;
        }
        if (returnType == char.class) {
            return '\0';
        }
        return null;
    }

    private record ManaReceiverHandler(ReceiverTarget target) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if (method.getDeclaringClass() == Object.class) {
                return handleObjectMethod(proxy, method, args, "GolemLogixManaReceiver", target);
            }
            return switch (method.getName()) {
                case "getManaReceiverLevel" -> target.manaReceiverLevel();
                case "getManaReceiverPos" -> target.manaReceiverPos();
                case "getCurrentMana" -> target.currentMana();
                case "isFull" -> target.isFullForMana();
                case "receiveMana" -> {
                    if (args != null && args.length == 1 && args[0] instanceof Number n) {
                        target.receiveMana(n.intValue());
                    }
                    yield null;
                }
                case "canReceiveManaFromBursts" -> target.canReceiveManaFromBursts();
                default -> defaultReturn(method.getReturnType());
            };
        }
    }

    private record SparkAttachableHandler(ReceiverTarget target) implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            if (method.getDeclaringClass() == Object.class) {
                return handleObjectMethod(proxy, method, args, "GolemLogixSparkAttachable", target);
            }
            return switch (method.getName()) {
                case "canAttachSpark" -> target.canAttachSpark();
                case "canHaveAugment" -> Boolean.FALSE;
                case "getAvailableSpaceForMana" -> target.availableSpaceForMana();
                case "areIncomingTransfersDone" -> target.areIncomingTransfersDone();
                case "getAttachedSpark" -> {
                    Object spark = target.findAttachedSparkEntity();
                    yield spark != null && method.getReturnType().isInstance(spark) ? spark : null;
                }
                case "attachSpark" -> null;
                default -> defaultReturn(method.getReturnType());
            };
        }
    }
}
