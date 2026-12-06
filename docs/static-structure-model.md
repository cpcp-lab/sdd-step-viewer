# Static Structure: `step.model`

This document describes the classes of package `step.model`: the typed entity classes that hold the geometry and topology of a STEP solid. It is part of the static structure described in `static-structure.md`. The package covers requirement FR-1.3 and the design goals NFR-3.1 to NFR-3.3.

The entities are built from the records of `step.p21` by `step.build` (see `static-structure.md` §5 and `dynamic-process.md`). `step.model` itself depends only on `geom`; it does not know the file syntax.

The implementation will be in `src/main/java/step/model/`.

## 1. Root and inheritance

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

## 2. Geometry: points, directions, placements

The table gives each class's STEP attributes in their file order. Attributes in brackets are optional (`$`).

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `CartesianPoint` | `CARTESIAN_POINT` | `coordinates` | A point. `toVec3()` returns its coordinates. 2D points occur only in pcurves, which are ignored (FR-1.5). |
| `Direction` | `DIRECTION` | `directionRatios` | A direction. `toUnitVec3()` normalizes it. |
| `Vector` | `VECTOR` | `orientation: Direction`, `magnitude` | A direction with a length. Used by `Line`. |
| `Axis2Placement3D` | `AXIS2_PLACEMENT_3D` | `location`, [`axis`], [`refDirection`] | A local coordinate system. `toFrame()` returns a `Frame3`: `axis` gives z (default (0,0,1)), and `refDirection` projected onto the plane normal to z gives x (default (1,0,0)). Surfaces and conics use it as their position. |

## 3. Geometry: curves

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
| `RationalBSplineCurveWithKnots` | complex instance `(… B_SPLINE_CURVE_WITH_KNOTS … RATIONAL_B_SPLINE_CURVE …)` | `weightsData` | NURBS. Evaluates in homogeneous coordinates and divides by the weight. It is built from a `ComplexRecord` (see `static-structure.md` §5.2). |
| `SurfaceCurve` | `SURFACE_CURVE` | `curve3d: Curve`, `associatedGeometry`, `masterRepresentation` | A curve on surfaces. Only `curve3d` is used: every `Curve` method delegates to it. The pcurves in `associatedGeometry` are not read (FR-1.5). |
| `SeamCurve` | `SEAM_CURVE` | (same as `SurfaceCurve`) | The seam edge of a closed surface. Behaves like `SurfaceCurve`. |

Because `SurfaceCurve` delegates to its 3D curve, an `EdgeCurve` treats wrapped curves (Open CASCADE files) and bare curves (`sldprt2step` files) the same way (FR-1.4).

## 4. Geometry: surfaces

`Surface` defines `Vec3 evaluate(double u, double v)` and `Vec3 normal(double u, double v)`. Rendering uses them for depth display (FR-3.3), and they are needed to orient faces.

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ElementarySurface` (abstract) | `ELEMENTARY_SURFACE` | `position: Axis2Placement3D` | Holds the local frame. |
| `Plane` | `PLANE` | — | S(u, v) = o + u · x + v · y. Normal: z. |
| `CylindricalSurface` | `CYLINDRICAL_SURFACE` | `radius` | S(u, v) = o + r (cos u · x + sin u · y) + v · z. |
| `ConicalSurface` | `CONICAL_SURFACE` | `radius`, `semiAngle` | S(u, v) = o + (r + v tan α)(cos u · x + sin u · y) + v · z. The angle is in radians (the files declare radian as the plane-angle unit). |
| `ToroidalSurface` | `TOROIDAL_SURFACE` | `majorRadius`, `minorRadius` | S(u, v) = o + (R + r cos v)(cos u · x + sin u · y) + r sin v · z. |

## 5. Geometry: solid

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ManifoldSolidBrep` | `MANIFOLD_SOLID_BREP` | `outer: ClosedShell` | The solid. This is the root of the topology tree, and every file in the dataset has exactly one. |

## 6. Topology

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
| `ManifoldSolidBrep` | (see section 5) | | shell | |

## 7. Representation

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `Representation` | `REPRESENTATION` | `items`, `contextOfItems` | A container for representation items. The context (a complex instance holding units and tolerance) is not modeled. Length units are assumed to be mm, as declared in every file of the dataset. |
| `AdvancedBrepShapeRepresentation` | `ADVANCED_BREP_SHAPE_REPRESENTATION` | (same) | The entry point: its `items` contain the `ManifoldSolidBrep`. |

Product-structure entities (`PRODUCT`, `PRODUCT_DEFINITION`, …), contexts, and units are not modeled. They carry no geometry.

## 8. Visitor

`StepEntity.accept(EntityVisitor v)` calls the `visit` method for the entity's concrete type (double dispatch). `EntityVisitor` declares one `visit` method per concrete class. `EntityVisitorAdapter` implements them all with empty bodies, so a visitor can override only the ones it needs.

New operations over the model can then be added as visitors without changing the entity classes. Examples:

- statistics (counts by type);
- the structure tree of FR-3.1;
- export for debugging.
