package com.sourcevolt.anticheatvolt.spigot.movement;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaperMovementPredictorTest {

    @Test
    void excludesBlocksWithSpecialMovementPhysics() {
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.COBWEB));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.SWEET_BERRY_BUSH));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.HONEY_BLOCK));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.SLIME_BLOCK));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.SOUL_SAND));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.SOUL_SOIL));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.POWDER_SNOW));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.BUBBLE_COLUMN));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.SCAFFOLDING));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.LADDER));
        assertTrue(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.VINE));
    }

    @Test
    void keepsOrdinaryFrictionSurfacesInTheCalibrationSet() {
        assertFalse(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.STONE));
        assertFalse(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.ICE));
        assertFalse(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.BLUE_ICE));
        assertFalse(PaperMovementPredictor.isUnsupportedMovementMaterial(Material.PACKED_ICE));
    }
}
