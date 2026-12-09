package com.sourcevolt.anticheatvolt.spigot;

public enum SubPlatform {
    PAPER("Paper");

    private final String name;

    SubPlatform(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public boolean isThis() {
        return this == PAPER;
    }

    public static SubPlatform getSubPlatform() {
        return PAPER;
    }
}
