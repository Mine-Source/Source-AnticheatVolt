package com.sourcevolt.anticheatvolt.universal;

public enum Platform {

    PAPER("paper", "Paper", false),
    VELOCITY("velocity", "Velocity", true);

    private final String name, completeName;
    private final boolean proxy;

    Platform(String name, String completeName, boolean proxy) {
        this.name = name;
        this.completeName = completeName;
        this.proxy = proxy;
    }

    public String getCompleteName() {
        return completeName;
    }

    public String getName() {
        return name;
    }

    public boolean isProxy() {
        return proxy;
    }
}
