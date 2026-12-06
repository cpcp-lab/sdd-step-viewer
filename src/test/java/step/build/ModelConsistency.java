package step.build;

import java.util.ArrayList;
import java.util.List;

import geom.Vec3;
import step.model.Curve;
import step.model.EdgeCurve;
import step.model.EdgeLoop;
import step.model.FaceSurface;
import step.model.ManifoldSolidBrep;
import step.model.OrientedEdge;
import step.model.Surface;
import step.model.Vertex;

/**
 * The geometric consistency checks of {@code .steering/2026-12-06-1_basics.md} §4.3. Each
 * check returns the list of violations, so that a failing test shows all of them.
 * Edges without a curve and faces without a surface are not checked.
 */
public final class ModelConsistency {

    private ModelConsistency() {
    }

    /** Runs all checks. */
    public static List<String> check(StepModel model, double tolerance) {
        List<String> problems = new ArrayList<String>();
        problems.addAll(verticesOnCurves(model, tolerance));
        problems.addAll(verticesOnSurfaces(model, tolerance));
        problems.addAll(closedLoops(model));
        return problems;
    }

    /** The start and end vertex of each edge lie on its curve. */
    public static List<String> verticesOnCurves(StepModel model, double tolerance) {
        List<String> problems = new ArrayList<String>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (EdgeCurve e : solid.getOuter().collect(EdgeCurve.class)) {
                if (!e.hasCurve()) {
                    continue;
                }
                Curve c = e.getEdgeGeometry();
                for (Vertex v : new Vertex[] {e.start(), e.end()}) {
                    Vec3 p = v.point();
                    double d = c.evaluate(c.parameterOf(p)).distance(p);
                    if (d > tolerance) {
                        problems.add(e + ": " + v + " is " + d + " from " + c);
                    }
                }
            }
        }
        return problems;
    }

    /** Every vertex of a face's loops lies on the face's surface. */
    public static List<String> verticesOnSurfaces(StepModel model, double tolerance) {
        List<String> problems = new ArrayList<String>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (FaceSurface f : solid.getOuter().collect(FaceSurface.class)) {
                Surface s = f.getFaceGeometry();
                if (s == null) {
                    continue;
                }
                for (Vertex v : f.collect(Vertex.class)) {
                    double d = s.distanceTo(v.point());
                    if (d > tolerance) {
                        problems.add(f + ": " + v + " is " + d + " from " + s);
                    }
                }
            }
        }
        return problems;
    }

    /** In each loop, every edge starts at the vertex where the previous one ends. */
    public static List<String> closedLoops(StepModel model) {
        List<String> problems = new ArrayList<String>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (EdgeLoop loop : solid.getOuter().collect(EdgeLoop.class)) {
                List<OrientedEdge> edges = loop.getEdgeList();
                for (int i = 0; i < edges.size(); i++) {
                    OrientedEdge a = edges.get(i);
                    OrientedEdge b = edges.get((i + 1) % edges.size());
                    if (a.end() != b.start()) {
                        problems.add(loop + ": " + a + " ends at " + a.end() + " but " + b + " starts at "
                                + b.start());
                    }
                }
            }
        }
        return problems;
    }
}
