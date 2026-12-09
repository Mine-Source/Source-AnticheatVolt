package com.sourcevolt.anticheatvolt.api.protocols;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.NegativityPlayer;
import com.sourcevolt.anticheatvolt.api.events.PlayerEvent;

class CheckManagerSignatureTest {

    @Test
    void acceptsSupportedCheckArguments() {
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] { PlayerEvent.class }));
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, NegativityPlayer.class, CheckData.class
        }));
        assertTrue(CheckManager.hasValidParameters(new Class<?>[] {
                PlayerEvent.class, CheckData.class, NegativityPlayer.class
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
}
