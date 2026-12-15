package com.sourcevolt.anticheatvolt.api.packets.nms.versions;

/**
 * Minecraft 1.21.5 shares the 1.21.6 packet mapping in this adapter family,
 * but uses its own exact block-state registry.
 */
public class Version1_21_05 extends Version1_21_06 {

    public Version1_21_05() {
        super("1.21.5", "/versions/v1_21_5/");
    }
}
