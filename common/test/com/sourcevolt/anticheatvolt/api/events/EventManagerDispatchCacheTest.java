package com.sourcevolt.anticheatvolt.api.events;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class EventManagerDispatchCacheTest {

    static class ParentEvent implements Event {}
    static class ChildEvent extends ParentEvent {}

    static class ListenerFixture {
        @EventListener
        public void onParent(ParentEvent event) {}
    }

    @SuppressWarnings("unchecked")
    private static Map<ListenerCaller, EventListener> dispatchFor(Class<?> eventType) throws Exception {
        Method method = EventManager.class.getDeclaredMethod("getDispatchForClass", Class.class);
        method.setAccessible(true);
        return (Map<ListenerCaller, EventListener>) method.invoke(null, eventType);
    }

    @AfterEach
    void cleanup() {
        EventManager.unregisterEventForClass(ParentEvent.class);
        EventManager.unregisterEventForClass(ChildEvent.class);
    }

    @Test
    void cachesResolvedDispatchAndInvalidatesAfterRegistration() throws Exception {
        Map<ListenerCaller, EventListener> initial = dispatchFor(ChildEvent.class);
        assertSame(initial, dispatchFor(ChildEvent.class));

        Method listenerMethod = ListenerFixture.class.getDeclaredMethod("onParent", ParentEvent.class);
        EventListener annotation = listenerMethod.getAnnotation(EventListener.class);
        ListenerCaller listener = event -> {};

        @SuppressWarnings("unchecked")
        Class<Event> parentEventType = (Class<Event>) (Class<?>) ParentEvent.class;
        EventManager.registerListener(listener, parentEventType, annotation);

        Map<ListenerCaller, EventListener> refreshed = dispatchFor(ChildEvent.class);
        assertNotSame(initial, refreshed);
        assertTrue(refreshed.containsKey(listener));
        assertSame(refreshed, dispatchFor(ChildEvent.class));
    }
}
