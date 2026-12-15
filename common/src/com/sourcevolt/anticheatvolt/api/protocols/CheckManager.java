package com.sourcevolt.anticheatvolt.api.protocols;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.entity.Player;
import com.sourcevolt.anticheatvolt.api.events.EventListener;
import com.sourcevolt.anticheatvolt.api.events.Listeners;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.detections.Cheat;
import com.sourcevolt.anticheatvolt.universal.monitor.MonitorType;
import com.sourcevolt.anticheatvolt.universal.monitor.cpu.CpuMonitor;

/**
 * Dispatches detection methods by event type. The index is built once during
 * startup and resolves inherited event parameter types lazily per runtime type.
 */
public class CheckManager implements Listeners {

    private static final int CONDITION_COUNT = CheckConditions.values().length;

    private final List<CheckMethod> allChecks = new ArrayList<>();
    private final Map<Class<?>, List<CheckMethod>> checksByEvent;
    private final ConcurrentHashMap<Class<?>, List<CheckMethod>> dispatchCache = new ConcurrentHashMap<>();

    public CheckManager(List<Cheat> cheats) {
        Map<Class<?>, List<CheckMethod>> index = new HashMap<>();
        for (Cheat cheat : cheats) {
            for (Method method : cheat.getClass().getMethods()) {
                Check check = method.getAnnotation(Check.class);
                if (check == null) {
                    continue;
                }

                Class<?>[] parameterTypes = method.getParameterTypes();
                if (!hasValidParameters(parameterTypes)) {
                    Adapter.getAdapter().getLogger().warn("Invalid parameters in check " + check.name()
                            + ". Expected one PlayerEvent as the first parameter, followed only by "
                            + "VoltPlayer and/or CheckData: " + method);
                    continue;
                }

                List<MethodArgument> arguments = new ArrayList<>(parameterTypes.length);
                for (int i = 0; i < parameterTypes.length; i++) {
                    Class<?> parameterType = parameterTypes[i];
                    if (i == 0) {
                        arguments.add(MethodArgument.EVENT);
                    } else if (parameterType == VoltPlayer.class) {
                        arguments.add(MethodArgument.SOURCE_ANTICHEAT_VOLT_PLAYER);
                    } else {
                        arguments.add(MethodArgument.CHECK_DATA);
                    }
                }

                CheckMethod checkMethod = new CheckMethod(cheat, check, method,
                        arguments.toArray(new MethodArgument[0]));
                cheat.getChecks().add(check);
                allChecks.add(checkMethod);
                index.computeIfAbsent(parameterTypes[0], ignored -> new ArrayList<>()).add(checkMethod);
            }
        }

        Map<Class<?>, List<CheckMethod>> immutableIndex = new HashMap<>();
        index.forEach((eventType, methods) ->
                immutableIndex.put(eventType, Collections.unmodifiableList(new ArrayList<>(methods))));
        this.checksByEvent = Collections.unmodifiableMap(immutableIndex);
    }

    /**
     * Check handlers receive exactly one event instance. Accepting a second
     * event parameter is unsafe: a subclass-typed second argument may not be
     * compatible with every runtime event dispatched to the handler.
     */
    static boolean hasValidParameters(Class<?>[] parameterTypes) {
        if (parameterTypes == null || parameterTypes.length == 0
                || !PlayerEvent.class.isAssignableFrom(parameterTypes[0])) {
            return false;
        }

        for (int i = 1; i < parameterTypes.length; i++) {
            Class<?> parameterType = parameterTypes[i];
            if (PlayerEvent.class.isAssignableFrom(parameterType)
                    || (parameterType != VoltPlayer.class
                    && !CheckData.class.isAssignableFrom(parameterType))) {
                return false;
            }
        }
        return true;
    }

    public List<CheckMethod> getCheckMethodForCheat(Cheat cheat) {
        return allChecks.stream().filter(check -> check.getCheat().equals(cheat)).collect(Collectors.toList());
    }

    /**
     * A check declared for a base event class must also receive its subclasses.
     * Cache the resolved set so normal packet dispatch remains constant-time.
     */
    private List<CheckMethod> getChecksForEvent(Class<?> runtimeEventType) {
        return dispatchCache.computeIfAbsent(runtimeEventType, eventType -> {
            List<CheckMethod> applicable = new ArrayList<>();
            checksByEvent.forEach((declaredType, methods) -> {
                if (declaredType.isAssignableFrom(eventType)) {
                    applicable.addAll(methods);
                }
            });
            return Collections.unmodifiableList(applicable);
        });
    }

    @EventListener
    public void onPlayerEvent(PlayerEvent event) {
        if (!event.hasPlayer()) {
            return;
        }
        List<CheckMethod> eventChecks = getChecksForEvent(event.getClass());
        if (eventChecks.isEmpty()) {
            return;
        }

        Player player = event.getPlayer();
        VoltPlayer sourceanticheatvoltPlayer = VoltPlayer.getVoltPlayer(player);
        if (!sourceanticheatvoltPlayer.canBeCheck()) {
            return;
        }

        // Allocate the shared tri-state cache only if this event actually
        // reaches a cached predicate. Most event types do not need this array.
        // Values: 0 = not evaluated, 1 = false, 2 = true.
        byte[] conditionResults = null;
        CpuMonitor cpu = MonitorType.CPU.getMonitor();
        boolean measureCpu = cpu.isEnabled();
        for (CheckMethod check : eventChecks) {
            try {
                if (!check.getCheat().isActive()
                        || !sourceanticheatvoltPlayer.hasDetectionActive(check.getCheat())
                        || !check.getCheat().checkActive(check.getCheck().name())) {
                    continue;
                }

                // Avoid a nanoTime read for every check when profiling is disabled.
                long beginTime = measureCpu ? System.nanoTime() : 0L;
                if (!check.ignoreCancel) {
                    boolean conditionsPassed = true;
                    for (CheckConditions condition : check.conditions) {
                        boolean passed;
                        if (condition.shouldBeCached()) {
                            if (conditionResults == null) {
                                conditionResults = new byte[CONDITION_COUNT];
                            }
                            int index = condition.ordinal();
                            byte cached = conditionResults[index];
                            if (cached == 0) {
                                passed = condition.check(player);
                                conditionResults[index] = passed ? (byte) 2 : (byte) 1;
                            } else {
                                passed = cached == 2;
                            }
                        } else {
                            passed = condition.check(player);
                        }
                        if (!passed) {
                            conditionsPassed = false;
                            break;
                        }
                    }
                    if (!conditionsPassed) {
                        continue;
                    }
                }

                check.invoke(event, sourceanticheatvoltPlayer);
                if (measureCpu) {
                    cpu.getMeasureForDetection(check.getCheat().getKey())
                            .add(check.getCheck().name(), (System.nanoTime() - beginTime) / 1_000);
                }
            } catch (RuntimeException failure) {
                Adapter.getAdapter().getLogger().printError("Check dispatch preconditions failed for check "
                        + check.getCheck().name() + " (" + check.getCheat().getKey() + "), event "
                        + event.getClass().getSimpleName() + " and player " + player.getName(), failure);
            }
        }
    }

    public static class CheckMethod {
        private final Cheat cheat;
        private final Check check;
        private final Method method;
        private final MethodArgument[] arguments;
        private final CheckConditions[] conditions;
        private final boolean ignoreCancel;

        public CheckMethod(Cheat cheat, Check check, Method method, MethodArgument... arguments) {
            this.cheat = cheat;
            this.check = check;
            this.method = method;
            this.arguments = arguments;
            // Annotation array access returns a defensive copy. Snapshot once
            // at registration instead of cloning it for every movement packet.
            this.conditions = check.conditions();
            this.ignoreCancel = check.ignoreCancel();
        }


        public Cheat getCheat() {
            return cheat;
        }

        public Check getCheck() {
            return check;
        }

        public Method getMethod() {
            return method;
        }

        public void invoke(PlayerEvent event, VoltPlayer player) {
            try {
                Object[] args = new Object[arguments.length];
                for (int i = 0; i < arguments.length; i++) {
                    switch (arguments[i]) {
                        case EVENT:
                            args[i] = event;
                            break;
                        case CHECK_DATA:
                            args[i] = player.getCheckData(cheat);
                            break;
                        case SOURCE_ANTICHEAT_VOLT_PLAYER:
                            args[i] = player;
                            break;
                        default:
                            throw new IllegalStateException("Unhandled check argument " + arguments[i]);
                    }
                }

                method.invoke(cheat, args);
            } catch (ReflectiveOperationException | RuntimeException failure) {
                Throwable cause = failure instanceof InvocationTargetException
                        && ((InvocationTargetException) failure).getCause() != null
                        ? ((InvocationTargetException) failure).getCause() : failure;
                Adapter.getAdapter().getLogger().printError("Check " + check.name()
                        + " failed for event " + event.getClass().getSimpleName()
                        + " and player " + player.getPlayer().getName(), cause);
            }
        }
    }

    public enum MethodArgument {
        EVENT, SOURCE_ANTICHEAT_VOLT_PLAYER, CHECK_DATA
    }
}
