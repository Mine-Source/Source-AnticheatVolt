package com.sourcevolt.anticheatvolt.api.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.VoltPlayer;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

class CheckManagerSignatureTest {

    @Test
    void acceptsSupportedCheckArguments() {
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] { PlayerEvent.class }));
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, VoltPlayer.class, CheckData.class
        }));
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, CheckData.class, VoltPlayer.class
        }));
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, ExampleData.class
        }));
    }

    @Test
    void rejectsMissingOrInvalidFirstEventArgument() {
        assertFalse(CheckManager.hasValidParameters(null));
        assertFalse(CheckManager.hasValidParameters(new Class<?>[0]));
        assertFalse(CheckManager.hasValidParameters(new Class<?>[] { String.class }));
    }

    @Test
    void rejectsSecondEventArgumentAndUnknownArguments() {
        assertFalse(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, PlayerEvent.class
        }));
        assertFalse(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, String.class
        }));
    }
    private static final class ExampleData extends CheckData {
        private ExampleData(VoltPlayer player) {
            super(player);
        }
    }

}
