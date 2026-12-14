package qupath.ext.wizardwand;

import java.util.ArrayList;
import java.util.List;

import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;

import javafx.scene.input.MouseButton;

/**
 * Decisions and geometry steps applied to an annotation when a wand stroke ends.
 */
final class StrokePostProcessing {

    private StrokePostProcessing() {}

    /**
     * Whether a mouse release ends a wand stroke whose result should be post-processed.
     *
     * @param wasDrawing whether a stroke was in progress when the button was released
     * @param released the button that was released
     * @return true only for a primary-button release that ends a stroke
     */
    static boolean shouldRun(boolean wasDrawing, MouseButton released) {
        return wasDrawing && released == MouseButton.PRIMARY;
    }

    /**
     * Fill the holes a stroke made, leaving holes that were there before it.
     *
     * @param geom the annotation geometry after the stroke
     * @param atPress the annotation geometry before the stroke, or null if it did not exist
     * @param minHoleArea holes of at least this area are kept; 0 or less fills holes of any size
     * @return the filled geometry, or {@code geom} itself if nothing changed
     */
    static Geometry fillNewHoles(Geometry geom, Geometry atPress, int minHoleArea) {
        GeometryFactory factory = geom.getFactory();
        List<Polygon> holesAtPress = holePolygons(atPress);
        int n = geom.getNumGeometries();
        List<Geometry> parts = new ArrayList<>(n);
        boolean changed = false;
        for (int i = 0; i < n; i++) {
            Geometry part = geom.getGeometryN(i);
            if (!(part instanceof Polygon polygon) || polygon.getNumInteriorRing() == 0) {
                parts.add(part);
                continue;
            }
            List<LinearRing> kept = new ArrayList<>();
            for (int h = 0; h < polygon.getNumInteriorRing(); h++) {
                LinearRing ring = polygon.getInteriorRingN(h);
                Polygon hole = factory.createPolygon(ring);
                boolean largeEnough = minHoleArea > 0 && hole.getArea() >= minHoleArea;
                if (largeEnough || liesInAny(hole, holesAtPress))
                    kept.add(ring);
            }
            if (kept.size() == polygon.getNumInteriorRing()) {
                parts.add(part);
            } else {
                parts.add(factory.createPolygon(polygon.getExteriorRing(), kept.toArray(LinearRing[]::new)));
                changed = true;
            }
        }
        if (!changed)
            return geom;
        // A filled hole may now contain a smaller part of the same geometry; the union absorbs it.
        return parts.size() == 1 ? parts.getFirst() : factory.buildGeometry(parts).union();
    }

    /**
     * Remove the small fragments a subtracting stroke cut off, leaving small parts that were
     * already separate before it. The largest part is always kept.
     *
     * @param geom the annotation geometry after the stroke
     * @param atPress the annotation geometry before the stroke, or null if it did not exist
     * @param minArea parts of at least this area are kept; 0 or less keeps every part
     * @return the cleaned geometry, or {@code geom} itself if nothing changed
     */
    static Geometry removeNewIslands(Geometry geom, Geometry atPress, int minArea) {
        int n = geom.getNumGeometries();
        if (n <= 1 || minArea <= 0)
            return geom;

        List<Geometry> smallAtPress = new ArrayList<>();
        if (atPress != null) {
            for (int i = 0; i < atPress.getNumGeometries(); i++) {
                Geometry part = atPress.getGeometryN(i);
                if (part.getArea() < minArea)
                    smallAtPress.add(part);
            }
        }

        List<Geometry> kept = new ArrayList<>();
        double largestArea = 0;
        int largestIdx = 0;
        for (int i = 0; i < n; i++) {
            Geometry part = geom.getGeometryN(i);
            double area = part.getArea();
            if (area > largestArea) {
                largestArea = area;
                largestIdx = i;
            }
            if (area >= minArea || liesInAny(part, smallAtPress)) {
                kept.add(part);
            }
        }
        if (kept.isEmpty()) {
            kept.add(geom.getGeometryN(largestIdx));
        }
        if (kept.size() == n)
            return geom;
        if (kept.size() == 1)
            return kept.getFirst();
        return geom.getFactory().buildGeometry(kept);
    }

    private static List<Polygon> holePolygons(Geometry geom) {
        List<Polygon> holes = new ArrayList<>();
        if (geom == null)
            return holes;
        for (int i = 0; i < geom.getNumGeometries(); i++) {
            if (geom.getGeometryN(i) instanceof Polygon polygon) {
                for (int h = 0; h < polygon.getNumInteriorRing(); h++)
                    holes.add(geom.getFactory().createPolygon(polygon.getInteriorRingN(h)));
            }
        }
        return holes;
    }

    private static boolean liesInAny(Geometry part, List<? extends Geometry> regions) {
        if (regions.isEmpty() || part.isEmpty())
            return false;
        var point = part.getInteriorPoint();
        for (Geometry region : regions) {
            if (region.covers(point))
                return true;
        }
        return false;
    }
}
