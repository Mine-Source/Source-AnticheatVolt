package com.sourcevolt.anticheatvolt.api.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.sourcevolt.anticheatvolt.api.maths.Point;
import com.sourcevolt.anticheatvolt.api.location.Vector;

class BoundingBoxTest {

    @Test
    void detectsIntersectionWhenBoxesCrossWithoutContainingVertices() {
        BoundingBox horizontal = new BoundingBox(0, 0, 0, 4, 1, 1);
        BoundingBox vertical = new BoundingBox(1, -1, 0, 2, 2, 1);
        assertTrue(horizontal.isCollide(vertical));
        assertTrue(vertical.isCollide(horizontal));
    }

    @Test
    void treatsTouchingFacesAsIntersection() {
        BoundingBox first = new BoundingBox(0, 0, 0, 1, 1, 1);
        BoundingBox second = new BoundingBox(1, 0, 0, 2, 1, 1);
        assertTrue(first.isCollide(second));
    }

    @Test
    void rejectsSeparatedBoxes() {
        BoundingBox first = new BoundingBox(0, 0, 0, 1, 1, 1);
        BoundingBox second = new BoundingBox(1.01, 0, 0, 2, 1, 1);
        assertFalse(first.isCollide(second));
    }

    @Test
    void clampsNearestPointOnEveryAxisWithFractionalCoordinates() {
        BoundingBox box = new BoundingBox(1, 2, 3, 4, 6, 8);
        Point nearest = box.getNearestPoint(new Point(2.25, 9.5, -1.0));
        assertEquals(2.25, nearest.x, 1.0E-9);
        assertEquals(6.0, nearest.y, 1.0E-9);
        assertEquals(3.0, nearest.z, 1.0E-9);
    }


    @Test
    void rayIntersectionFindsNearestForwardFace() {
        BoundingBox box = new BoundingBox(0, 0, 0, 1, 1, 1);
        Point hit = box.getIntersectPoint(new Point(-2, 0.5, 0.5), new Vector(1, 0, 0));

        assertEquals(0.0, hit.x, 1.0E-9);
        assertEquals(0.5, hit.y, 1.0E-9);
        assertEquals(0.5, hit.z, 1.0E-9);
    }

    @Test
    void rayStartingInsideBoxReturnsItsOrigin() {
        BoundingBox box = new BoundingBox(0, 0, 0, 1, 1, 1);
        Point hit = box.getIntersectPoint(new Point(0.25, 0.5, 0.75), new Vector(0, 1, 0));

        assertEquals(0.25, hit.x, 1.0E-9);
        assertEquals(0.5, hit.y, 1.0E-9);
        assertEquals(0.75, hit.z, 1.0E-9);
    }

    @Test
    void rayParallelToAndOutsideBoxDoesNotIntersect() {
        BoundingBox box = new BoundingBox(0, 0, 0, 1, 1, 1);
        assertNull(box.getIntersectPoint(new Point(-1, 2, 0.5), new Vector(0, 0, 1)));
    }

    @Test
    void rayPointingAwayFromBoxDoesNotIntersect() {
        BoundingBox box = new BoundingBox(0, 0, 0, 1, 1, 1);
        assertNull(box.getIntersectPoint(new Point(2, 0.5, 0.5), new Vector(1, 0, 0)));
    }

    @Test
    void zeroOrNonFiniteRayDirectionIsRejected() {
        BoundingBox box = new BoundingBox(0, 0, 0, 1, 1, 1);
        assertNull(box.getIntersectPoint(new Point(0.5, 0.5, 0.5), new Vector(0, 0, 0)));
        assertNull(box.getIntersectPoint(new Point(0.5, 0.5, 0.5), new Vector(Double.NaN, 0, 0)));
    }


    @Test
    void rejectsNonFiniteGeometry() {
        BoundingBox invalid = new BoundingBox(Double.NaN, 0, 0, 1, 1, 1);
        BoundingBox valid = new BoundingBox(0, 0, 0, 1, 1, 1);

        assertFalse(invalid.isCollide(valid));
        assertFalse(invalid.isIn(0.5, 0.5, 0.5));
        assertNull(invalid.getIntersectPoint(new Point(-1, 0.5, 0.5), new Vector(1, 0, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> valid.getNearestPoint(new Point(Double.POSITIVE_INFINITY, 0, 0)));
    }

    @Test
    void returnsTheInputPointWhenItIsInsideTheBox() {
        BoundingBox box = new BoundingBox(1, 2, 3, 4, 6, 8);
        Point nearest = box.getNearestPoint(new Point(2.25, 4.5, 5.0));
        assertEquals(2.25, nearest.x, 1.0E-9);
        assertEquals(4.5, nearest.y, 1.0E-9);
        assertEquals(5.0, nearest.z, 1.0E-9);
    }
}
