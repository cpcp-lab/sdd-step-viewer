# Static Structure

This document describes the classes that hold STEP data in the viewer, and what each class does. The functional requirements it covers are FR-1.1 to FR-1.5 in `requirements.md`, and the design goals are NFR-3.1 to NFR-3.4.

## 1. Overview

The STEP data is held in two layers, and each layer has its own package:

| Package | Layer | Contents |
| --- | --- | --- |
| `step.p21` | **Syntax** (ISO 10303-21) | An untyped image of the file. Each `#n = …` instance becomes a record that holds a type name and parameter values, and no geometric meaning. |
| `step.model` | **Semantics** (ISO 10303-42/43, AP214) | Typed entity classes whose inheritance follows the STEP EXPRESS schema, for example `Circle extends Conic extends Curve`. |
| `step.build` | Conversion | Turns the records of `step.p21` into entities of `step.model`. |
| `geom` | Mathematics | Value types for vectors and points (`Vec3`, `Vec2`). These are not STEP entities. |

```
geometry.step ──[Part21Reader]──▶ Part21File (records) ──[ModelBuilder + EntityFactory]──▶ StepModel (entities)
```

The two layers are kept separate for two reasons:

- The parser does not need to know which entity types exist.
- The model does not need to know the file syntax.

New entity types can therefore be added to the model without changing the parser.

## 2. Package `geom`: mathematical value types

These are small immutable value classes that represent coordinates in calculations. A `CartesianPoint` is a STEP entity (it has an id and a name); a `Vec3` is just a value.

| Class | Overview |
| --- | --- |
| `Vec3` | Immutable 3D vector or point (`x`, `y`, `z`). Methods: `add`, `sub`, `scale`, `dot`, `cross`, `length`, `normalize`. |
| `Vec2` | Immutable 2D vector, for projected coordinates. |
| `Frame3` | An orthonormal frame: origin plus axes `x`, `y`, `z`. Converts between local and global coordinates. `Axis2Placement3D` produces one. |

## 3. Package `step.p21`: syntax layer

### 3.1 Classes

| Class | Overview |
| --- | --- |
| `Part21Reader` | Reads a file and returns a `Part21File`. It uses `Lexer` and parses the HEADER and DATA sections. It does not depend on whitespace or line breaks (FR-1.4). |
| `Lexer` | Splits the text into `Token`s: keywords, `#n` references, numbers, strings, enumerations (`.T.`), `$`, `*`, and punctuation. It skips comments (`/* … */`). |
| `Token` | One token: a `TokenType` (enum) and its text. |
| `Part21File` | The result of parsing: a `Header` plus a map from instance id to `InstanceRecord`. |
| `Header` | The values of `FILE_DESCRIPTION`, `FILE_NAME`, and `FILE_SCHEMA` (e.g. the exporter name and the AP214 schema). |
| `InstanceRecord` (abstract) | One `#n = …` instance. Holds `id`. |
| `SimpleRecord` | A simple instance `TYPE(params…)`: a type name plus a list of `Parameter`s. |
| `ComplexRecord` | A complex instance `(TYPE_A(…) TYPE_B(…) …)`: an ordered list of partial `SimpleRecord`s, one for each type (FR-1.2). |

### 3.2 Parameter values

Parameter values form a small class hierarchy. Each class answers only the accessors that make sense for it. For example, `asDouble()` on a `StringParam` throws `Part21Exception`. A builder can therefore read values without `instanceof` checks (NFR-3.2).

```
Parameter (abstract)    asDouble(), asInt(), asString(), asBoolean(), asReference(), asList(), isUnset()
├── NumberParam         12, 7., 1.E-07
├── StringParam         'text'
├── EnumParam           .T., .F., .UNSPECIFIED., .PCURVE_S1.   (asBoolean() for .T./.F.)
├── ReferenceParam      #123
├── ListParam           ( … )
├── UnsetParam          $   (optional value omitted)
├── DerivedParam        *   (value derived from other attributes, e.g. ORIENTED_EDGE start/end)
└── TypedParam          LENGTH_MEASURE(1.E-07)   (a value wrapped in a defined type)
```

## 4. Package `step.model`: entity classes

### 4.1 Root and inheritance

The Java root class `StepEntity` is an implementation device: EXPRESS has no common supertype of all entities. Below it, the hierarchy follows AP214 / ISO 10303-42, with intermediate supertypes kept where they carry shared attributes or behavior. Classes in *italics* are abstract.

```
StepEntity*                              id, name; accept(EntityVisitor)
├── RepresentationItem*
│   ├── GeometricRepresentationItem*
│   │   ├── Point*
│   │   │   └── CartesianPoint
│   │   ├── Direction
│   │   ├── Vector
│   │   ├── Placement*
│   │   │   └── Axis2Placement3D
│   │   ├── Curve*                       evaluate(t), parameterOf(p), range()
│   │   │   ├── Line
│   │   │   ├── Conic*
│   │   │   │   ├── Circle
│   │   │   │   └── Ellipse
│   │   │   ├── BSplineCurve*
│   │   │   │   └── BSplineCurveWithKnots
│   │   │   │       └── RationalBSplineCurveWithKnots
│   │   │   └── SurfaceCurve
│   │   │       └── SeamCurve
│   │   ├── Surface*                     evaluate(u, v), normal(u, v)
│   │   │   └── ElementarySurface*
│   │   │       ├── Plane
│   │   │       ├── CylindricalSurface
│   │   │       ├── ConicalSurface
│   │   │       └── ToroidalSurface
│   │   └── SolidModel*
│   │       └── ManifoldSolidBrep
│   └── TopologicalRepresentationItem*   children()   (Composite)
│       ├── Vertex*
│       │   └── VertexPoint
│       ├── Edge*                        start(), end()
│       │   ├── EdgeCurve
│       │   └── OrientedEdge
│       ├── Loop*
│       │   └── EdgeLoop
│       ├── FaceBound
│       │   └── FaceOuterBound
│       ├── Face*
│       │   └── FaceSurface*
│       │       └── AdvancedFace
│       └── ConnectedFaceSet*
│           └── ClosedShell
└── Representation
    └── ShapeRepresentation
        └── AdvancedBrepShapeRepresentation
```

(* abstract)

The hierarchy simplifies the standard in a few places:

- `EDGE_LOOP` is a subtype of both `LOOP` and `PATH` in the standard. `PATH` is not modeled.
- Intermediate supertypes that carry nothing used here are omitted: `BOUNDED_CURVE`, `CONNECTED_FACE_SET` in the geometric branch, and `REPRESENTATION_CONTEXT` subtypes.

### 4.2 Geometry: points, directions, placements

The table gives each class's STEP attributes in their file order. Attributes in brackets are optional (`$`).

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `CartesianPoint` | `CARTESIAN_POINT` | `coordinates` | A point. `toVec3()` returns its coordinates. 2D points occur only in pcurves, which are ignored (FR-1.5). |
| `Direction` | `DIRECTION` | `directionRatios` | A direction. `toUnitVec3()` normalizes it. |
| `Vector` | `VECTOR` | `orientation: Direction`, `magnitude` | A direction with a length. Used by `Line`. |
| `Axis2Placement3D` | `AXIS2_PLACEMENT_3D` | `location`, [`axis`], [`refDirection`] | A local coordinate system. `toFrame()` returns a `Frame3`: `axis` gives z (default (0,0,1)), and `refDirection` projected onto the plane normal to z gives x (default (1,0,0)). Surfaces and conics use it as their position. |

### 4.3 Geometry: curves

`Curve` defines the polymorphic interface that the projection code uses (NFR-3.2):

- `Vec3 evaluate(double t)`: the point at parameter `t`.
- `double parameterOf(Vec3 p)`: the parameter of a point on the curve. It is used to find the parameter range of an edge from its two vertices.
- `ParameterRange range()`: the natural range of the parameter, e.g. [0, 2π) for a circle, or the knot range for a B-spline.
- `boolean isPeriodic()`: whether the curve is closed (circle, ellipse, closed B-spline).

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `Line` | `LINE` | `pnt: CartesianPoint`, `dir: Vector` | C(t) = pnt + t · dir. Unbounded; the edge's vertices trim it. |
| `Conic` (abstract) | `CONIC` | `position: Axis2Placement3D` | Holds the local frame common to circles and ellipses. |
| `Circle` | `CIRCLE` | `radius` | C(t) = c + r (cos t · x + sin t · y) in the position frame. |
| `Ellipse` | `ELLIPSE` | `semiAxis1`, `semiAxis2` | C(t) = c + a cos t · x + b sin t · y. |
| `BSplineCurve` (abstract) | `B_SPLINE_CURVE` | `degree`, `controlPointsList`, `curveForm`, `closedCurve`, `selfIntersect` | Holds the control points and the degree. |
| `BSplineCurveWithKnots` | `B_SPLINE_CURVE_WITH_KNOTS` | `knotMultiplicities`, `knots`, `knotSpec` | Expands the knots by their multiplicities, and evaluates the curve with de Boor's algorithm. |
| `RationalBSplineCurveWithKnots` | complex instance `(… B_SPLINE_CURVE_WITH_KNOTS … RATIONAL_B_SPLINE_CURVE …)` | `weightsData` | NURBS. Evaluates in homogeneous coordinates and divides by the weight. It is built from a `ComplexRecord` (see 5.2). |
| `SurfaceCurve` | `SURFACE_CURVE` | `curve3d: Curve`, `associatedGeometry`, `masterRepresentation` | A curve on surfaces. Only `curve3d` is used: every `Curve` method delegates to it. The pcurves in `associatedGeometry` are not read (FR-1.5). |
| `SeamCurve` | `SEAM_CURVE` | (same as `SurfaceCurve`) | The seam edge of a closed surface. Behaves like `SurfaceCurve`. |

Because `SurfaceCurve` delegates to its 3D curve, an `EdgeCurve` treats wrapped curves (Open CASCADE files) and bare curves (`sldprt2step` files) the same way (FR-1.4).

### 4.4 Geometry: surfaces

`Surface` defines `Vec3 evaluate(double u, double v)` and `Vec3 normal(double u, double v)`. Rendering uses them for depth display (FR-3.3), and they are needed to orient faces.

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ElementarySurface` (abstract) | `ELEMENTARY_SURFACE` | `position: Axis2Placement3D` | Holds the local frame. |
| `Plane` | `PLANE` | — | S(u, v) = o + u · x + v · y. Normal: z. |
| `CylindricalSurface` | `CYLINDRICAL_SURFACE` | `radius` | S(u, v) = o + r (cos u · x + sin u · y) + v · z. |
| `ConicalSurface` | `CONICAL_SURFACE` | `radius`, `semiAngle` | S(u, v) = o + (r + v tan α)(cos u · x + sin u · y) + v · z. The angle is in radians (the files declare radian as the plane-angle unit). |
| `ToroidalSurface` | `TOROIDAL_SURFACE` | `majorRadius`, `minorRadius` | S(u, v) = o + (R + r cos v)(cos u · x + sin u · y) + r sin v · z. |

### 4.5 Geometry: solid

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ManifoldSolidBrep` | `MANIFOLD_SOLID_BREP` | `outer: ClosedShell` | The solid. This is the root of the topology tree, and every file in the dataset has exactly one. |

### 4.6 Topology

The topological classes form a **Composite**: `TopologicalRepresentationItem.children()` returns the sub-elements, and leaf elements (vertices) return an empty list. The structure tree view of FR-3.1 and model-wide traversal use this.

| Class | STEP entity | Attributes | `children()` | Overview |
| --- | --- | --- | --- | --- |
| `VertexPoint` | `VERTEX_POINT` | `vertexGeometry: CartesianPoint` | — | A vertex. |
| `Edge` (abstract) | `EDGE` | — | — | Declares `start()` and `end()`. |
| `EdgeCurve` | `EDGE_CURVE` | `edgeStart`, `edgeEnd`, `edgeGeometry: Curve`, `sameSense` | start, end | An edge, with its geometry trimmed by the two vertices. If `sameSense` is false, the edge runs against the curve's direction. If `edgeStart == edgeEnd`, the edge is closed (a full circle, FR-1.4). `sample(n)` returns points along the edge for drawing (FR-2.4). |
| `OrientedEdge` | `ORIENTED_EDGE` | `edgeElement: EdgeCurve`, `orientation` | edge | An edge used in a loop, possibly reversed. Its `start()` and `end()` are derived: they are the `*` attributes in the file, and are swapped when `orientation` is false. |
| `EdgeLoop` | `EDGE_LOOP` | `edgeList: List<OrientedEdge>` | edges | A closed chain of oriented edges. |
| `FaceBound` | `FACE_BOUND` | `bound: EdgeLoop`, `orientation` | loop | One boundary of a face. If `orientation` is false, the loop is used reversed. |
| `FaceOuterBound` | `FACE_OUTER_BOUND` | (same as `FaceBound`) | loop | Marks the outer boundary. Only `sldprt2step` files use it (FR-1.4). |
| `AdvancedFace` | `ADVANCED_FACE` | `bounds: List<FaceBound>`, `faceGeometry: Surface`, `sameSense` | bounds | A face: part of a surface, bounded by its loops. If `sameSense` is false, the face's outward normal is opposite to the surface normal. |
| `ClosedShell` | `CLOSED_SHELL` | `cfsFaces: List<AdvancedFace>` | faces | The closed boundary of the solid. |
| `ManifoldSolidBrep` | (see 4.5) | | shell | |

### 4.7 Representation

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `Representation` | `REPRESENTATION` | `items`, `contextOfItems` | A container for representation items. The context (a complex instance holding units and tolerance) is not modeled. Length units are assumed to be mm, as declared in every file of the dataset. |
| `AdvancedBrepShapeRepresentation` | `ADVANCED_BREP_SHAPE_REPRESENTATION` | (same) | The entry point: its `items` contain the `ManifoldSolidBrep`. |

Product-structure entities (`PRODUCT`, `PRODUCT_DEFINITION`, …), contexts, and units are not modeled. They carry no geometry.

### 4.8 Visitor

`StepEntity.accept(EntityVisitor v)` calls the `visit` method for the entity's concrete type (double dispatch). `EntityVisitor` declares one `visit` method per concrete class. `EntityVisitorAdapter` implements them all with empty bodies, so a visitor can override only the ones it needs.

New operations over the model can then be added as visitors without changing the entity classes. Examples:

- statistics (counts by type);
- the structure tree of FR-3.1;
- export for debugging.

## 5. Package `step.build`: from records to entities

### 5.1 Classes

| Class | Overview |
| --- | --- |
| `ModelBuilder` | Builds a `StepModel` from a `Part21File`. It finds each `ADVANCED_BREP_SHAPE_REPRESENTATION` and builds the entities reachable from it. References are resolved on demand: `resolve(id)` builds the referenced entity the first time and caches it. Forward references therefore need no special handling, and an instance that is shared (e.g. a vertex used by several edges) becomes one Java object. |
| `EntityFactory` | **Factory.** Maps a STEP type name (`"CIRCLE"`) to an `EntityBuilder`, through a registry `Map<String, EntityBuilder>` that is filled at start-up. Complex instances are looked up by the sorted set of their type names (see 5.2). Unknown types go to the policy of FR-1.5. |
| `EntityBuilder` (interface) | `StepEntity build(InstanceRecord r, ModelBuilder ctx)`. There is one implementation per entity type, written as an anonymous inner class because Java 5 has no lambdas. Each builder reads the parameters in the order of the STEP attributes, and calls `ctx.resolve(...)` for references. |
| `SkipPolicy` | Decides what happens to types that have no builder: skip silently (the pcurve-related types of FR-1.5), or skip and record a warning. Only instances that the builder reaches from the shape representation are checked. Product-structure instances are never reached and cause no warnings, and the `contextOfItems` reference is not followed. |
| `StepModel` | The result: the `ManifoldSolidBrep`(s), a map from id to entity, the `Header`, and the list of warnings. |
| `Part21Exception` / `ModelBuildException` | Errors in syntax, and errors in content (e.g. a reference to an instance that does not exist, or a parameter of the wrong kind). |

### 5.2 Complex instances

The dataset contains three kinds of complex instance:

| Type names in the complex instance | Handling |
| --- | --- |
| `B_SPLINE_CURVE`, `B_SPLINE_CURVE_WITH_KNOTS`, `RATIONAL_B_SPLINE_CURVE`, … | Built as a `RationalBSplineCurveWithKnots`. The builder takes the control points and the degree from the `B_SPLINE_CURVE` part, the knots from the `B_SPLINE_CURVE_WITH_KNOTS` part, and the weights from the `RATIONAL_B_SPLINE_CURVE` part. |
| `GEOMETRIC_REPRESENTATION_CONTEXT`, `GLOBAL_UNIT_ASSIGNED_CONTEXT`, … and `…PARAMETRIC_REPRESENTATION_CONTEXT` | Skipped. The first is the 3D context (not modeled); the second belongs to pcurves. |
| `NAMED_UNIT`, `SI_UNIT`, `LENGTH_UNIT` / `PLANE_ANGLE_UNIT` / `SOLID_ANGLE_UNIT` | Skipped (units are assumed: mm and radian). |

## 6. Mapping to the design goals

| Goal | Where it is applied |
| --- | --- |
| Inheritance (NFR-3.1) | The `step.model` hierarchy follows the EXPRESS supertypes. Shared attributes live in the abstract classes: `position` in `Conic` / `ElementarySurface`, and the control points in `BSplineCurve`. |
| Polymorphism (NFR-3.2) | `Curve.evaluate`, `Surface.evaluate` / `normal`, `Edge.start` / `end`, `TopologicalRepresentationItem.children`, and `Parameter.asXxx`. Callers never test the concrete type. |
| Factory | `EntityFactory` and the `EntityBuilder` registry. |
| Composite | The topology tree, through `children()`. |
| Visitor | `EntityVisitor` / `accept`. |
| Delegation / Decorator-like wrapping | `SurfaceCurve` forwards to its 3D curve. |
| Package separation (NFR-3.4) | Dependencies go in one direction only: `step.build` → `step.p21` and `step.model`, and `step.model` → `geom`. `step.p21` and `step.model` do not depend on each other. |
