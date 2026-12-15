package com.sourcevolt.anticheatvolt.api.protocols;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.entity.Player;

class CheckConditionsTest {

    @Test
    void noTridentConditionAcceptsAnEmptyMainHand() {
        Player player = (Player) Proxy.newProxyInstance(
                Player.class.getClassLoader(),
                new Class<?>[] { Player.class },
                (proxy, method, args) -> null);

        assertTrue(CheckConditions.NO_USE_TRIDENT.check(player));
    }
}
