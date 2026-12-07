package step.build;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import geom.Vec3;
import step.model.AdvancedBrepShapeRepresentation;
import step.model.AdvancedFace;
import step.model.Axis2Placement3D;
import step.model.BSplineCurveWithKnots;
import step.model.CartesianPoint;
import step.model.Circle;
import step.model.ClosedShell;
import step.model.Curve;
import step.model.CylindricalSurface;
import step.model.Direction;
import step.model.Edge;
import step.model.EdgeCurve;
import step.model.EdgeLoop;
import step.model.Ellipse;
import step.model.Face;
import step.model.FaceBound;
import step.model.FaceOuterBound;
import step.model.Line;
import step.model.Loop;
import step.model.ManifoldSolidBrep;
import step.model.OrientedEdge;
import step.model.Plane;
import step.model.Point;
import step.model.RationalBSplineCurveWithKnots;
import step.model.RepresentationItem;
import step.model.SeamCurve;
import step.model.StepEntity;
import step.model.Surface;
import step.model.SurfaceCurve;
import step.model.Vector;
import step.model.Vertex;
import step.model.VertexPoint;
import step.p21.ComplexRecord;
import step.p21.InstanceRecord;
import step.p21.Parameter;
import step.p21.SimpleRecord;

/**
 * <b>Factory</b>: maps a STEP type name, or the key of a complex instance, to the
 * {@link EntityBuilder} that builds it. A new entity type is supported by registering one
 * more builder; the parser and {@link ModelBuilder} do not change.
 */
public class EntityFactory {

    private final Map<String, EntityBuilder> builders = new HashMap<String, EntityBuilder>();

    /** Registers {@code builder} for records whose {@link InstanceRecord#key()} is {@code key}. */
    public void register(String key, EntityBuilder builder) {
        builders.put(key, builder);
    }

    /** Returns the builder for {@code key}, or {@code null} if there is none. */
    public EntityBuilder get(String key) {
        return builders.get(key);
    }

    /** Returns the registered keys, sorted. */
    public Set<String> keys() {
        return new TreeSet<String>(builders.keySet());
    }

    /** Returns a factory with the builders of all supported types. */
    public static EntityFactory standard() {
        EntityFactory f = new EntityFactory();
        registerPlacement(f);
        registerCurves(f);
        registerSurfaces(f);
        registerTopology(f);
        return f;
    }

    // ---- points, directions, placements ----------------------------------------------

    private static void registerPlacement(EntityFactory f) {
        f.register("CARTESIAN_POINT", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new CartesianPoint(s.getId(), s.param(0).asString(), vec3(s, s.param(1)));
            }
        });
        f.register("DIRECTION", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new Direction(s.getId(), s.param(0).asString(), vec3(s, s.param(1)));
            }
        });
        f.register("VECTOR", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new Vector(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Direction.class), s.param(2).asDouble());
            }
        });
        f.register("AXIS2_PLACEMENT_3D", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                CartesianPoint location = ctx.require(s.getId(), s.param(1), CartesianPoint.class);
                Direction axis = s.param(2).isUnset() ? null : ctx.require(s.getId(), s.param(2), Direction.class);
                Direction ref = s.param(3).isUnset() ? null : ctx.require(s.getId(), s.param(3), Direction.class);
                return new Axis2Placement3D(s.getId(), s.param(0).asString(), location, axis, ref);
            }
        });
    }

    // ---- curves -----------------------------------------------------------------------

    private static void registerCurves(EntityFactory f) {
        f.register("LINE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new Line(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), CartesianPoint.class),
                        ctx.require(s.getId(), s.param(2), Vector.class));
            }
        });
        f.register("CIRCLE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new Circle(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Axis2Placement3D.class), s.param(2).asDouble());
            }
        });
        // ELLIPSE(name, position, semi_axis_1, semi_axis_2)
        f.register("ELLIPSE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                Axis2Placement3D position = ctx.require(s.getId(), s.param(1), Axis2Placement3D.class);
                try {
                    return new Ellipse(s.getId(), s.param(0).asString(), position, s.param(2).asDouble(),
                            s.param(3).asDouble());
                } catch (IllegalArgumentException e) {
                    return malformed(ctx, r, e);
                }
            }
        });
        // B_SPLINE_CURVE_WITH_KNOTS(name, degree, control_points_list, curve_form, closed_curve,
        // self_intersect, knot_multiplicities, knots, knot_spec)
        f.register("B_SPLINE_CURVE_WITH_KNOTS", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                try {
                    return new BSplineCurveWithKnots(s.getId(), s.param(0).asString(), s.param(1).asInt(),
                            ctx.resolveList(s.param(2), CartesianPoint.class), s.param(3).asEnum(),
                            s.param(4).asEnum(), s.param(5).asEnum(), ints(s.param(6)), doubles(s.param(7)),
                            s.param(8).asEnum());
                } catch (IllegalArgumentException e) {
                    return malformed(ctx, r, e);
                }
            }
        });
        // The rational B-spline is a complex instance: B_SPLINE_CURVE(degree, control_points_list,
        // curve_form, closed_curve, self_intersect), B_SPLINE_CURVE_WITH_KNOTS(knot_multiplicities,
        // knots, knot_spec), RATIONAL_B_SPLINE_CURVE(weights_data), and REPRESENTATION_ITEM(name),
        // with the supertypes that have no attributes.
        f.register(complexKey("BOUNDED_CURVE", "B_SPLINE_CURVE", "B_SPLINE_CURVE_WITH_KNOTS", "CURVE",
                "GEOMETRIC_REPRESENTATION_ITEM", "RATIONAL_B_SPLINE_CURVE", "REPRESENTATION_ITEM"),
                new EntityBuilder() {
                    @Override
                    public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                        ComplexRecord c = r.asComplex();
                        SimpleRecord curve = c.part("B_SPLINE_CURVE");
                        SimpleRecord knots = c.part("B_SPLINE_CURVE_WITH_KNOTS");
                        SimpleRecord rational = c.part("RATIONAL_B_SPLINE_CURVE");
                        SimpleRecord item = c.part("REPRESENTATION_ITEM");
                        try {
                            return new RationalBSplineCurveWithKnots(c.getId(), item.param(0).asString(),
                                    curve.param(0).asInt(), ctx.resolveList(curve.param(1), CartesianPoint.class),
                                    curve.param(2).asEnum(), curve.param(3).asEnum(), curve.param(4).asEnum(),
                                    ints(knots.param(0)), doubles(knots.param(1)), knots.param(2).asEnum(),
                                    doubles(rational.param(0)));
                        } catch (IllegalArgumentException e) {
                            return malformed(ctx, r, e);
                        }
                    }
                });
        // SURFACE_CURVE(name, curve_3d, associated_geometry, master_representation):
        // the pcurves in associated_geometry are not followed (FR-1.5).
        f.register("SURFACE_CURVE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                Curve curve3d = ctx.optional(s.param(1), Curve.class);
                return curve3d == null ? null : new SurfaceCurve(s.getId(), s.param(0).asString(), curve3d);
            }
        });
        f.register("SEAM_CURVE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                Curve curve3d = ctx.optional(s.param(1), Curve.class);
                return curve3d == null ? null : new SeamCurve(s.getId(), s.param(0).asString(), curve3d);
            }
        });
    }

    // ---- surfaces ---------------------------------------------------------------------

    private static void registerSurfaces(EntityFactory f) {
        f.register("PLANE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new Plane(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Axis2Placement3D.class));
            }
        });
        f.register("CYLINDRICAL_SURFACE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new CylindricalSurface(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Axis2Placement3D.class), s.param(2).asDouble());
            }
        });
    }

    // ---- topology and representation --------------------------------------------------

    private static void registerTopology(EntityFactory f) {
        f.register("VERTEX_POINT", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new VertexPoint(s.getId(), s.param(0).asString(), ctx.require(s.getId(), s.param(1), Point.class));
            }
        });
        // The curve may be of an unsupported type: the edge is then kept without a curve.
        f.register("EDGE_CURVE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new EdgeCurve(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Vertex.class),
                        ctx.require(s.getId(), s.param(2), Vertex.class),
                        ctx.optional(s.param(3), Curve.class),
                        s.param(4).asBoolean());
            }
        });
        // ORIENTED_EDGE(name, *, *, edge_element, orientation): the derived start and end are ignored.
        f.register("ORIENTED_EDGE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new OrientedEdge(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(3), Edge.class), s.param(4).asBoolean());
            }
        });
        f.register("EDGE_LOOP", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new EdgeLoop(s.getId(), s.param(0).asString(), ctx.resolveList(s.param(1), OrientedEdge.class));
            }
        });
        f.register("FACE_BOUND", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new FaceBound(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Loop.class), s.param(2).asBoolean());
            }
        });
        f.register("FACE_OUTER_BOUND", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new FaceOuterBound(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), Loop.class), s.param(2).asBoolean());
            }
        });
        // The surface may be of an unsupported type: the face is then kept without a surface.
        f.register("ADVANCED_FACE", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                List<FaceBound> bounds = ctx.resolveList(s.param(1), FaceBound.class);
                Surface surface = ctx.optional(s.param(2), Surface.class);
                return new AdvancedFace(s.getId(), s.param(0).asString(), bounds, surface, s.param(3).asBoolean());
            }
        });
        f.register("CLOSED_SHELL", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new ClosedShell(s.getId(), s.param(0).asString(), ctx.resolveList(s.param(1), Face.class));
            }
        });
        f.register("MANIFOLD_SOLID_BREP", new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new ManifoldSolidBrep(s.getId(), s.param(0).asString(),
                        ctx.require(s.getId(), s.param(1), ClosedShell.class));
            }
        });
        // ADVANCED_BREP_SHAPE_REPRESENTATION(name, items, context_of_items): the context is not followed.
        f.register(ModelBuilder.ROOT_TYPE, new EntityBuilder() {
            @Override
            public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
                SimpleRecord s = r.asSimple();
                return new AdvancedBrepShapeRepresentation(s.getId(), s.param(0).asString(),
                        ctx.resolveList(s.param(1), RepresentationItem.class));
            }
        });
    }

    /** Returns the key of a complex instance of the given types: their names, sorted, joined by '+'. */
    static String complexKey(String... typeNames) {
        List<String> names = new ArrayList<String>(Arrays.asList(typeNames));
        Collections.sort(names);
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (sb.length() > 0) {
                sb.append('+');
            }
            sb.append(n);
        }
        return sb.toString();
    }

    /**
     * Records a warning that {@code r} could not be built from its values, and returns
     * {@code null}, so that it is skipped: an edge on such a curve keeps no curve, and is
     * drawn as a placeholder.
     */
    private static StepEntity malformed(ModelBuilder ctx, InstanceRecord r, IllegalArgumentException e) {
        ctx.warn("#" + r.getId() + " " + r.key() + ": malformed, skipped: " + e.getMessage());
        return null;
    }

    /** Reads a list of integers. */
    private static int[] ints(Parameter list) {
        List<Parameter> c = list.asList();
        int[] result = new int[c.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = c.get(i).asInt();
        }
        return result;
    }

    /** Reads a list of numbers. */
    private static double[] doubles(Parameter list) {
        List<Parameter> c = list.asList();
        double[] result = new double[c.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = c.get(i).asDouble();
        }
        return result;
    }

    /** Reads a list of three numbers. */
    private static Vec3 vec3(SimpleRecord s, Parameter list) {
        List<Parameter> c = list.asList();
        if (c.size() != 3) {
            throw new ModelBuildException(s.getTypeName() + ": expected 3 coordinates but found " + c.size(),
                    s.getId());
        }
        return new Vec3(c.get(0).asDouble(), c.get(1).asDouble(), c.get(2).asDouble());
    }
}
