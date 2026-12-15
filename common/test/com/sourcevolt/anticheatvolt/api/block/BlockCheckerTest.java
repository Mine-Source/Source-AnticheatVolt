package com.sourcevolt.anticheatvolt.api.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.item.Material;
import com.sourcevolt.anticheatvolt.api.location.Location;

class BlockCheckerTest {

    @Test
    void hasOtherIsFalseWhenEveryBlockMatchesOneOfSeveralAllowedTypes() {
        BlockChecker checker = new BlockChecker(
                block("minecraft:water"),
                block("minecraft:lava"));

        assertFalse(checker.hasOther("WATER", "LAVA"));
    }

    @Test
    void hasOtherIsTrueWhenAtLeastOneBlockMatchesNoneOfTheAllowedTypes() {
        BlockChecker checker = new BlockChecker(
                block("minecraft:water"),
                block("minecraft:stone"));

        assertTrue(checker.hasOther("WATER", "LAVA"));
    }

    @Test
    void materialOverloadUsesTheSameInverseMatchingSemantics() {
        BlockChecker checker = new BlockChecker(block("minecraft:water"));
        assertFalse(checker.hasOther(new TestMaterial("WATER"), new TestMaterial("LAVA")));
        assertTrue(checker.hasOther(new TestMaterial("AIR")));
    }

    @Test
    void hasMatchesAnySuppliedTypeRatherThanRequiringAllTypes() {
        BlockChecker checker = new BlockChecker(block("minecraft:lava"));
        assertTrue(checker.has("WATER", "LAVA"));
    }

    private static Block block(String id) {
        Material material = new TestMaterial(id);
        return new Block() {
            @Override public Location getLocation() { return null; }
            @Override public Material getType() { return material; }
            @Override public int getX() { return 0; }
            @Override public int getY() { return 0; }
            @Override public int getZ() { return 0; }
            @Override public Block getRelative(BlockFace face) { return this; }
            @Override public boolean isLiquid() { return false; }
            @Override public void setType(Material type) { }
            @Override public boolean isWaterLogged() { return false; }
            @Override public Object getDefault() { return null; }
        };
    }

    private static final class TestMaterial extends Material {
        private final String id;
        private TestMaterial(String id) { this.id = id; }
        @Override public boolean isSolid() { return true; }
        @Override public boolean isTransparent() { return false; }
        @Override public String getId() { return id; }
        @Override public Object getDefault() { return null; }
    }
}
