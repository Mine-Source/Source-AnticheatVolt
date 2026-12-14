package com.sourcevolt.anticheatvolt.api.events;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sourcevolt.anticheatvolt.api.commands.CommandManager;
import com.sourcevolt.anticheatvolt.api.inventory.InventoryManager;
import com.sourcevolt.anticheatvolt.common.ConnectionManager;
import com.sourcevolt.anticheatvolt.common.FightListeners;
import com.sourcevolt.anticheatvolt.common.PacketListener;
import com.sourcevolt.anticheatvolt.common.server.GameEventsManager;
import com.sourcevolt.anticheatvolt.common.server.VoltPacketInListener;
import com.sourcevolt.anticheatvolt.common.server.VoltPacketOutListener;
import com.sourcevolt.anticheatvolt.common.server.ProxyEventsManager;
import com.sourcevolt.anticheatvolt.universal.Adapter;
import com.sourcevolt.anticheatvolt.universal.monitor.MonitorType;
import com.sourcevolt.anticheatvolt.universal.monitor.cpu.CpuMeasure;

public class EventManager {

	private static final ConcurrentHashMap<Class<?>, ConcurrentHashMap<ListenerCaller, EventListener>> EVENT_METHOD = new ConcurrentHashMap<>();
	private static final ConcurrentHashMap<Class<?>, Map<ListenerCaller, EventListener>> DISPATCH_CACHE = new ConcurrentHashMap<>();

	public static void load() {
		EVENT_METHOD.clear();
		DISPATCH_CACHE.clear();
		
		registerEvent(new CommandManager());
		registerEvent(new InventoryManager());
		registerEvent(new ConnectionManager());
		if(Adapter.getAdapter().getPlatformID().isProxy())
			registerEvent(new ProxyEventsManager());
		else {
			registerEvent(new PacketListener());
			registerEvent(new FightListeners());
			registerEvent(new GameEventsManager());

			registerEvent(new VoltPacketInListener());
			registerEvent(new VoltPacketOutListener());
		}
	}
	
	/**
	 * Add all event in the given class
	 * Warn: all registered event are removed when doing /sourceanticheatvolt reload.
	 *
	 * @param src the given object which contains event method
	 */
	public static void registerEvent(Listeners src) {
		if (src == null) {
			return;
		}
		/*if (src instanceof BakedListeners) {
			((BakedListeners) src).bakeListeners((eventClass, listener) -> registerListener((Listener) listener, (Class) eventClass));
			return;
		}*/
		
		try {
			checkClass(src);
		} catch (InstantiationException | IllegalAccessException e) {
			e.printStackTrace();
		}
	}
	
	/**
	 * Remove all event for the specified instance
	 *
	 * @param src the instance that will not longer be in listener
	 */
	public static void unregisterEvent(Listeners src) {
		if (src == null) {
			return;
		}
		EVENT_METHOD.forEach((eventType, listeners) -> {
			listeners.keySet().removeIf(listener -> {
				if (listener instanceof ReflectionBasedListener) {
					return ((ReflectionBasedListener) listener).source == src;
				}
				if (listener instanceof HandleBasedListener) {
					return ((HandleBasedListener) listener).source == src;
				}
				return false;
			});
			if (listeners.isEmpty()) {
				EVENT_METHOD.remove(eventType, listeners);
			}
		});
		DISPATCH_CACHE.clear();
	}
	
	/**
	 * Remove all event for the specified class, including ALL instance
	 *
	 * @param clazz the class removed
	 */
	public static void unregisterEventForClass(Class<?> clazz) {
		EVENT_METHOD.remove(clazz);
		DISPATCH_CACHE.clear();
	}
	
	private static void checkClass(Listeners src) throws InstantiationException, IllegalAccessException {
		Class<?> clazz = src.getClass();
		for(Method m : clazz.getDeclaredMethods()) {
			EventListener eventListener = m.getAnnotation(EventListener.class);
			if (eventListener == null) {
				continue;
			}
			if(m.getParameterCount() > 1)
				Adapter.getAdapter().getLogger().error("Too many arguments for method " + m.getName() + " in " + clazz.getCanonicalName());
			else if(m.getParameterCount() == 0)
				Adapter.getAdapter().getLogger().error("You forget the event for the method " + m.getName() + " in " + clazz.getCanonicalName());
			else {
				Class<?> paramEvent = m.getParameterTypes()[0];
				if(isAssignableFrom(paramEvent)) {
					ListenerCaller listener;
					try {
						listener = new HandleBasedListener(m, MethodHandles.privateLookupIn(clazz, MethodHandles.lookup()).unreflect(m), src);
					} catch (IllegalAccessException inaccessible) {
						if (!m.trySetAccessible()) {
							Adapter.getAdapter().getLogger().printError("Cannot access event listener " + m, inaccessible);
							continue;
						}
						listener = new ReflectionBasedListener(m, src);
					}
					registerListener(listener, (Class<Event>) paramEvent, eventListener);
				} else {
					Adapter.getAdapter().getLogger().error(paramEvent.getCanonicalName() + " isn't an Event ! (Located at " + clazz.getCanonicalName() + ")");
				}
			}
		}
	}
	
	public static void registerListener(ListenerCaller listener, Class<Event> paramEvent, EventListener eventListener) {
		EVENT_METHOD.computeIfAbsent(paramEvent, c -> new ConcurrentHashMap<>()).put(listener, eventListener);
		DISPATCH_CACHE.clear();
	}
	
	private static boolean isAssignableFrom(Class<?> clazz) {
		try {
			if(clazz.isAssignableFrom(Event.class))
				return true;
			for(Type type : clazz.getGenericInterfaces()) {
				if(type.getTypeName().equals(Event.class.getCanonicalName()))
					return true;
				else if(isAssignableFrom(Class.forName(type.getTypeName())))
					return true;
			}
			Class<?> parent = clazz.getSuperclass();
			if (parent != null && parent != Object.class)
				return isAssignableFrom(parent);
			return false;
		} catch (Exception e) {
			e.printStackTrace();
			return false;
		}
	}
	
	/**
	 * Call an event
	 *
	 * @param ev the event which have to be called
	 */
	public static void callEvent(Event ev) {
		CpuMeasure cpuMeasure = MonitorType.CPU.getMonitor().getMeasure(ev);
		Map<ListenerCaller, EventListener> map = getDispatchForClass(ev.getClass());
		if(ev instanceof CancellableEvent) {
			CancellableEvent cancel = (CancellableEvent) ev;
			callEvent(cancel, EventPriority.PRE, map, cpuMeasure);
			if(!cancel.isCancelled()) { // if pre event cancel
				callEvent(cancel, EventPriority.BASIC, map, cpuMeasure);
				if(!cancel.isCancelled()) { // if basic event cancel
					callEvent(cancel, EventPriority.POST, map, cpuMeasure);
				}
			}
		} else {
			callEvent(ev, EventPriority.PRE, map, cpuMeasure);
			callEvent(ev, EventPriority.BASIC, map, cpuMeasure);
			callEvent(ev, EventPriority.POST, map, cpuMeasure);
		}
	}
	
	private static void callEvent(Event ev, EventPriority priority, Map<ListenerCaller, EventListener> allMethods, CpuMeasure cpuMeasure) {
		allMethods.forEach((method, tag) -> {
			try {
				if(tag.priority().equals(priority)) {
					// Event dispatch is on the packet hot path. Avoid clock reads when
					// CPU monitoring is disabled; keep the measured path unchanged.
					long beginTime = cpuMeasure != null ? System.nanoTime() : 0L;
					method.call(ev);
					if(cpuMeasure != null) {
						cpuMeasure.add(method.getMethod().getName(), (System.nanoTime() - beginTime) / 1_000);
					}
				}
			} catch (Exception e) {
				Adapter.getAdapter().getLogger().printError("Event listener failed: " + method.getMethod().getDeclaringClass().getName() + "#" + method.getMethod().getName(), e);
			}
		});
	}
	
	/**
	 * Resolve listeners for an event type once. Packet events are extremely
	 * frequent, so avoid rebuilding and copying the same superclass listener
	 * map on every packet. Registration changes invalidate this cache.
	 */
	private static Map<ListenerCaller, EventListener> getDispatchForClass(Class<?> runtimeType) {
		return DISPATCH_CACHE.computeIfAbsent(runtimeType, eventType -> {
			Map<ListenerCaller, EventListener> merged = new HashMap<>();
			Class<?> current = eventType;
			while (current != null && current != Object.class) {
				Map<ListenerCaller, EventListener> listeners = EVENT_METHOD.get(current);
				if (listeners != null) {
					merged.putAll(listeners);
				}
				current = current.getSuperclass();
			}
			return Collections.unmodifiableMap(merged);
		});
	}
	
	public static class ReflectionBasedListener implements ListenerCaller {
		private final Method method;
		private final Object source;
		
		public ReflectionBasedListener(Method method, Object src) {
			this.method = method;
			this.source = src;
		}
		
		@Override
		public Method getMethod() {
			return method;
		}
		
		@Override
		public void call(Event ev) {
			try {
				method.invoke(source, ev);
			} catch (Exception e) {
				Adapter.getAdapter().getLogger().printError(
						"Event listener failed: " + method.getDeclaringClass().getName() + "#" + method.getName(), e);
			}
		}
	}
	
	public static class HandleBasedListener implements ListenerCaller {
		
		private final Method m;
		private final MethodHandle method;
		private final Object source;
		
		public HandleBasedListener(Method m, MethodHandle method, Object src) {
			this.m = m;
			this.method = method;
			this.source = src;
		}
		
		@Override
		public Method getMethod() {
			return m;
		}
		
		@Override
		public void call(Event ev) {
			try {
				method.invoke(source, ev);
			} catch (Throwable e) {
				Adapter.getAdapter().getLogger().printError("Event listener failed: " + m.getDeclaringClass().getName() + "#" + m.getName(), e);
			}
		}
	}
}
