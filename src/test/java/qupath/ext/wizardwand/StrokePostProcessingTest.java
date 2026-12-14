package qupath.ext.wizardwand;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;

import javafx.scene.input.MouseButton;

class StrokePostProcessingTest {

    private static final int MIN = 10000;

    /** 1000 x 1000 square with a 50 x 50 hole at (100,100). */
    private static final String SQUARE_WITH_HOLE =
            "POLYGON ((0 0, 1000 0, 1000 1000, 0 1000, 0 0), (100 100, 150 100, 150 150, 100 150, 100 100))";

    private static Geometry wkt(String s) {
        try {
            return new WKTReader().read(s);
        } catch (ParseException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static int holes(Geometry g) {
        int n = 0;
        for (int i = 0; i < g.getNumGeometries(); i++) {
            if (g.getGeometryN(i) instanceof Polygon p)
                n += p.getNumInteriorRing();
        }
        return n;
    }

    @Test
    void releaseWithoutAStrokeDoesNotPostProcess() {
        assertFalse(StrokePostProcessing.shouldRun(false, MouseButton.PRIMARY));
    }

    @Test
    void secondaryButtonReleaseDoesNotPostProcess() {
        assertFalse(StrokePostProcessing.shouldRun(false, MouseButton.SECONDARY));
        assertFalse(StrokePostProcessing.shouldRun(true, MouseButton.SECONDARY));
        assertFalse(StrokePostProcessing.shouldRun(true, MouseButton.MIDDLE));
    }

    @Test
    void primaryReleaseAfterAStrokePostProcesses() {
        assertTrue(StrokePostProcessing.shouldRun(true, MouseButton.PRIMARY));
    }

    @Test
    void holePresentAtPressIsKept() {
        Geometry atPress = wkt(SQUARE_WITH_HOLE);
        // The stroke added a bump on the right edge and made no hole.
        Geometry afterStroke = atPress.union(wkt("POLYGON ((990 400, 1100 400, 1100 500, 990 500, 990 400))"));
        Geometry out = StrokePostProcessing.fillNewHoles(afterStroke, atPress, MIN);
        assertEquals(1, holes(out));
        assertSame(afterStroke, out);
    }

    @Test
    void holeMadeByTheStrokeIsFilledAndOldHoleKept() {
        Geometry atPress = wkt(SQUARE_WITH_HOLE);
        // A C-shaped stroke closing a 40 x 40 pocket against the right edge.
        Geometry stroke = wkt("POLYGON ((990 400, 1100 400, 1100 500, 990 500, 990 480, 1040 480, 1040 440, 990 440, 990 400))");
        Geometry afterStroke = atPress.union(stroke);
        assertEquals(2, holes(afterStroke));
        Geometry out = StrokePostProcessing.fillNewHoles(afterStroke, atPress, MIN);
        assertEquals(1, holes(out));
        assertFalse(out.covers(wkt("POINT (125 125)")), "the hole present at press must stay open");
        assertTrue(out.covers(wkt("POINT (1020 460)")), "the hole made by the stroke must be filled");
    }

    @Test
    void oldHoleKeptWhenFillingAllHoles() {
        Geometry atPress = wkt(SQUARE_WITH_HOLE);
        Geometry out = StrokePostProcessing.fillNewHoles(atPress.copy(), atPress, 0);
        assertEquals(1, holes(out));
    }

    @Test
    void partlyPaintedOldHoleKeepsItsRemainder() {
        Geometry atPress = wkt(SQUARE_WITH_HOLE);
        Geometry afterStroke = atPress.union(wkt("POLYGON ((90 90, 120 90, 120 160, 90 160, 90 90))"));
        Geometry out = StrokePostProcessing.fillNewHoles(afterStroke, atPress, MIN);
        assertEquals(1, holes(out));
        assertFalse(out.covers(wkt("POINT (140 125)")));
    }

    @Test
    void newAnnotationFillsEverySmallHole() {
        Geometry drawn = wkt(SQUARE_WITH_HOLE);
        assertEquals(0, holes(StrokePostProcessing.fillNewHoles(drawn, null, MIN)));
        assertEquals(0, holes(StrokePostProcessing.fillNewHoles(drawn, null, 0)));
    }

    @Test
    void largeNewHoleIsKept() {
        Geometry drawn = wkt("POLYGON ((0 0, 1000 0, 1000 1000, 0 1000, 0 0), (100 100, 400 100, 400 400, 100 400, 100 100))");
        assertSame(drawn, StrokePostProcessing.fillNewHoles(drawn, null, MIN));
    }

    @Test
    void islandPresentAtPressIsKept() {
        // Main region plus a deliberate 50 x 50 island.
        Geometry atPress = wkt("MULTIPOLYGON (((0 0, 1000 0, 1000 1000, 0 1000, 0 0)), ((2000 0, 2050 0, 2050 50, 2000 50, 2000 0)))");
        // Erasing a notch from the main region, nowhere near the island.
        Geometry afterStroke = atPress.difference(wkt("POLYGON ((400 -10, 500 -10, 500 100, 400 100, 400 -10))"));
        Geometry out = StrokePostProcessing.removeNewIslands(afterStroke, atPress, MIN);
        assertEquals(2, out.getNumGeometries());
        assertTrue(out.covers(wkt("POINT (2025 25)")), "the island present at press must stay");
    }

    @Test
    void fragmentCutOffByTheStrokeIsRemovedAndOldIslandKept() {
        Geometry atPress = wkt("MULTIPOLYGON (((0 0, 1000 0, 1000 1000, 0 1000, 0 0)), ((2000 0, 2050 0, 2050 50, 2000 50, 2000 0)))");
        // Erasing an L-shaped band that cuts the 30 x 30 corner off the main region.
        Geometry eraser = wkt("POLYGON ((30 -10, 60 -10, 60 60, 30 60, 30 -10))")
                .union(wkt("POLYGON ((-10 30, 60 30, 60 60, -10 60, -10 30))"));
        Geometry afterStroke = atPress.difference(eraser);
        assertEquals(3, afterStroke.getNumGeometries());
        Geometry out = StrokePostProcessing.removeNewIslands(afterStroke, atPress, MIN);
        assertEquals(2, out.getNumGeometries());
        assertFalse(out.intersects(wkt("POINT (15 15)")), "the fragment cut off by the stroke must go");
        assertTrue(out.covers(wkt("POINT (2025 25)")), "the island present at press must stay");
    }

    @Test
    void fragmentsRemovedWhenNothingExistedAtPress() {
        Geometry g = wkt("MULTIPOLYGON (((0 0, 1000 0, 1000 1000, 0 1000, 0 0)), ((2000 0, 2050 0, 2050 50, 2000 50, 2000 0)))");
        assertEquals(1, StrokePostProcessing.removeNewIslands(g, null, MIN).getNumGeometries());
    }
}
