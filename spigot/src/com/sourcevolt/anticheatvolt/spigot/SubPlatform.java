package com.sourcevolt.anticheatvolt.spigot;

import java.util.Locale;

import org.bukkit.Bukkit;

public enum SubPlatform {

    CRAFTBUKKIT("CraftBukkit"),
    SPIGOT("Spigot"),
    FOLIA("Folia"),
    PAPER("Paper"),
    MOHIST("Mohist");

    private final String name;

    SubPlatform(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public boolean isThis() {
        return getSubPlatform() == this;
    }

    public static SubPlatform getSubPlatform() {
        String software = Bukkit.getServer().getName().toLowerCase(Locale.ROOT);
        if (software.contains("folia")) {
            return FOLIA;
        }
        if (software.contains("paper")) {
            return PAPER;
        }
        if (software.contains("mohist")) {
            return MOHIST;
        }
        if (software.contains("craftbukkit")) {
            return CRAFTBUKKIT;
        }
        return SPIGOT;
    }
}
