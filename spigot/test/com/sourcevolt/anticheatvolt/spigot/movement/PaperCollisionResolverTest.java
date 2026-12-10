package com.sourcevolt.anticheatvolt.spigot.movement;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

class PaperCollisionResolverTest {

    @Test
    void clipsPositiveAndNegativeHorizontalMovementAgainstActualAabbs() {
        BoundingBox player = new BoundingBox(0, 0, 0, 1, 2, 1);
        BoundingBox eastWall = new BoundingBox(2, 0, 0, 3, 2, 1);
        BoundingBox westWall = new BoundingBox(-2, 0, 0, -1, 2, 1);

        assertEquals(1.0D, PaperCollisionResolver.clipX(player, List.of(eastWall), 2.0D), 1.0E-9D);
        assertEquals(-1.0D, PaperCollisionResolver.clipX(player, List.of(westWall), -2.0D), 1.0E-9D);
    }

    @Test
    void clipsVerticalMovementAndPreservesUnobstructedMotion() {
        BoundingBox player = new BoundingBox(0, 1, 0, 1, 3, 1);
        BoundingBox ceiling = new BoundingBox(0, 4, 0, 1, 5, 1);
        BoundingBox floor = new BoundingBox(0, -1, 0, 1, 0, 1);

        assertEquals(1.0D, PaperCollisionResolver.clipY(player, List.of(ceiling), 2.0D), 1.0E-9D);
        assertEquals(-1.0D, PaperCollisionResolver.clipY(player, List.of(floor), -2.0D), 1.0E-9D);
        assertEquals(0.35D, PaperCollisionResolver.clipY(player, List.of(), 0.35D), 1.0E-9D);
    }

    @Test
    void ignoresObstaclesThatDoNotOverlapOnTheOtherAxes() {
        BoundingBox player = new BoundingBox(0, 0, 0, 1, 2, 1);
        BoundingBox distant = new BoundingBox(2, 4, 2, 3, 5, 3);

        assertEquals(2.0D, PaperCollisionResolver.clipX(player, List.of(distant), 2.0D), 1.0E-9D);
        assertEquals(2.0D, PaperCollisionResolver.clipY(player, List.of(distant), 2.0D), 1.0E-9D);
        assertEquals(2.0D, PaperCollisionResolver.clipZ(player, List.of(distant), 2.0D), 1.0E-9D);
    }
}
