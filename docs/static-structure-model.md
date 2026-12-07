# Static Structure: `step.model`

This document describes the classes of package `step.model`: the typed entity classes that hold the geometry and topology of a STEP solid. It is part of the static structure described in `static-structure.md`. The package covers requirement FR-1.3 and the design goals NFR-3.1 to NFR-3.3.

The entities are built from the records of `step.p21` by `step.build` (see `static-structure.md` §5 and `dynamic-process.md`). `step.model` itself depends only on `geom`; it does not know the file syntax.

The implementation is in `src/main/java/step/model/`. As of `.steering/2026-12-07-2_bspline-ellipse.md`, every class of this document is implemented except `ConicalSurface`, `ToroidalSurface`, and the visitor of section 8. (`Ellipse` and the B-spline curves were added in that stage.) These are added in later stages.

## 1. Root and inheritance

The Java root class `StepEntity` is an implementation device: EXPRESS has no common supertype of all entities. Below it, the hierarchy follows AP214 / ISO 10303-42, with intermediate supertypes kept where they carry shared attributes or behavior. Classes in *italics* are abstract.

```
StepEntity*                              id, name; getStepType()
├── RepresentationItem*
│   ├── GeometricRepresentationItem*
│   │   ├── Point*
│   │   │   └── CartesianPoint
│   │   ├── Direction
│   │   ├── Vector
│   │   ├── Placement*
│   │   │   └── Axis2Placement3D
│   │   ├── Curve*                       evaluate(t), parameterOf(p), isPeriodic()
│   │   │   ├── Line
│   │   │   ├── Conic*
│   │   │   │   ├── Circle
│   │   │   │   └── Ellipse
│   │   │   ├── BSplineCurve*
│   │   │   │   └── BSplineCurveWithKnots
│   │   │   │       └── RationalBSplineCurveWithKnots
│   │   │   └── SurfaceCurve
│   │   │       └── SeamCurve
│   │   ├── Surface*                     evaluate(u, v), normal(u, v), distanceTo(p), parameterOf(p), silhouetteRulings(d), intersect(o, d)
│   │   │   └── ElementarySurface*
│   │   │       ├── Plane
│   │   │       ├── CylindricalSurface
│   │   │       ├── ConicalSurface
│   │   │       └── ToroidalSurface
│   │   └── SolidModel*
│   │       └── ManifoldSolidBrep
│   └── TopologicalRepresentationItem*   children(), collect(type)   (Composite)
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

The class diagram below covers the geometric representation items of this section, section 4 (surfaces), and section 5 (solid). `Curve` is only a stub here; its subclasses are in section 3. Classes marked «see section N» are described in that section.

```plantuml
@startuml
set separator none
hide empty members
skinparam classAttributeIconSize 0
skinparam packageStyle rectangle

package "step.model" {
  abstract class StepEntity {
    - id : int
    - name : String
    + {abstract} getStepType() : String
  }
  abstract class RepresentationItem
  abstract class GeometricRepresentationItem

  abstract class Point
  class CartesianPoint {
    - coordinates : Vec3
    + toVec3() : Vec3
  }
  class Direction {
    - directionRatios : Vec3
    + toUnitVec3() : Vec3
  }
  class Vector {
    - magnitude : double
  }
  abstract class Placement
  class Axis2Placement3D {
    + toFrame() : Frame3
  }

  abstract class Curve <<see section 3>>

  abstract class Surface {
    + {abstract} evaluate(u : double, v : double) : Vec3
    + {abstract} normal(u : double, v : double) : Vec3
    + {abstract} distanceTo(p : Vec3) : double
    + {abstract} parameterOf(p : Vec3) : double[]
    + period() : double
    + silhouetteRulings(toViewer : Vec3) : double[]
    + intersect(origin : Vec3, direction : Vec3) : double[]
  }
  abstract class ElementarySurface
  class Plane
  class CylindricalSurface {
    - radius : double
  }
  class ConicalSurface {
    - radius : double
    - semiAngle : double
  }
  class ToroidalSurface {
    - majorRadius : double
    - minorRadius : double
  }

  abstract class SolidModel
  class ManifoldSolidBrep
  class ClosedShell <<see section 6>>
}

package "geom" {
  class Vec3
  class Frame3
}

StepEntity <|-- RepresentationItem
RepresentationItem <|-- GeometricRepresentationItem
GeometricRepresentationItem <|-- Point
Point <|-- CartesianPoint
GeometricRepresentationItem <|-- Direction
GeometricRepresentationItem <|-- Vector
GeometricRepresentationItem <|-- Placement
Placement <|-- Axis2Placement3D
GeometricRepresentationItem <|-- Curve
GeometricRepresentationItem <|-- Surface
Surface <|-- ElementarySurface
ElementarySurface <|-- Plane
ElementarySurface <|-- CylindricalSurface
ElementarySurface <|-- ConicalSurface
ElementarySurface <|-- ToroidalSurface
GeometricRepresentationItem <|-- SolidModel
SolidModel <|-- ManifoldSolidBrep

Vector --> "1" Direction : orientation
Axis2Placement3D --> "1" CartesianPoint : location
Axis2Placement3D --> "0..1" Direction : axis
Axis2Placement3D --> "0..1" Direction : refDirection
ElementarySurface --> "1" Axis2Placement3D : position
ManifoldSolidBrep --> "1" ClosedShell : outer

CartesianPoint ..> Vec3
Axis2Placement3D ..> Frame3
@enduml
```

The table gives each class's STEP attributes in their file order. Attributes in brackets are optional (`$`).

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `CartesianPoint` | `CARTESIAN_POINT` | `coordinates` | A point. `toVec3()` returns its coordinates. 2D points occur only in pcurves, which are ignored (FR-1.5). |
| `Direction` | `DIRECTION` | `directionRatios` | A direction. `toUnitVec3()` normalizes it. |
| `Vector` | `VECTOR` | `orientation: Direction`, `magnitude` | A direction with a length. Used by `Line`. |
| `Axis2Placement3D` | `AXIS2_PLACEMENT_3D` | `location`, [`axis`], [`refDirection`] | A local coordinate system. `toFrame()` returns a `Frame3`: `axis` gives z (default (0,0,1)), and `refDirection` projected onto the plane normal to z gives x (default (1,0,0)). Surfaces and conics use it as their position. |

## 3. Geometry: curves

```plantuml
@startuml
set separator none
hide empty members
skinparam classAttributeIconSize 0
skinparam packageStyle rectangle

package "step.model" {
  abstract class GeometricRepresentationItem
  abstract class Curve {
    + {abstract} evaluate(t : double) : Vec3
    + {abstract} parameterOf(p : Vec3) : double
    + isStraight() : boolean
    + isPeriodic() : boolean
    + period() : double
    + parameterBounds() : double[]
    + breaks() : double[]
    + isPiecewiseStraight() : boolean
  }
  class Line
  abstract class Conic
  class Circle {
    - radius : double
  }
  class Ellipse {
    - semiAxis1 : double
    - semiAxis2 : double
  }
  abstract class BSplineCurve {
    - degree : int
    - curveForm : String
    - closedCurve : boolean
    - selfIntersect : boolean
  }
  class BSplineCurveWithKnots {
    - knotMultiplicities : int[]
    - knots : double[]
    - knotSpec : String
  }
  class RationalBSplineCurveWithKnots {
    - weightsData : double[]
  }
  class SurfaceCurve
  class SeamCurve

  class CartesianPoint <<see section 2>>
  class Vector <<see section 2>>
  class Axis2Placement3D <<see section 2>>
}

GeometricRepresentationItem <|-- Curve
Curve <|-- Line
Curve <|-- Conic
Conic <|-- Circle
Conic <|-- Ellipse
Curve <|-- BSplineCurve
BSplineCurve <|-- BSplineCurveWithKnots
BSplineCurveWithKnots <|-- RationalBSplineCurveWithKnots
Curve <|-- SurfaceCurve
SurfaceCurve <|-- SeamCurve

Line --> "1" CartesianPoint : pnt
Line --> "1" Vector : dir
Conic --> "1" Axis2Placement3D : position
BSplineCurve --> "2..*" CartesianPoint : controlPointsList
SurfaceCurve --> "1" Curve : curve3d

note left of SurfaceCurve
  Every Curve method delegates
  to curve3d. The pcurves
  (associatedGeometry) are
  not read (FR-1.5).
end note

note bottom of RationalBSplineCurveWithKnots
  built from a complex instance
end note
@enduml
```

`Curve` defines the polymorphic interface that the projection code uses (NFR-3.2):

- `Vec3 evaluate(double t)`: the point at parameter `t`.
- `double parameterOf(Vec3 p)`: the parameter of a point on the curve. It is used to find the parameter range of an edge from its two vertices.
- `boolean isStraight()`: whether the curve is a straight line, so that two points describe any part of it. Only `Line` returns true (and `SurfaceCurve` when its 3D curve does). The tessellator uses it to draw a line edge as one segment.
- `boolean isPeriodic()` and `double period()`: whether the curve is closed and periodic in its parameter (circle, ellipse), and its period, e.g. 2π for a circle. `parameterOf` returns a value in [0, period) for a periodic curve. B-splines are not periodic, even closed ones.
- `double[] parameterBounds()`: {start, end} of the parameter of a bounded curve (a B-spline), or `null`. A closed edge on such a curve covers the whole of it.
- `double[] breaks()` and `boolean isPiecewiseStraight()`: the parameters where the pieces of the curve meet (the inner knots of a B-spline; none by default), and whether the curve is straight between them (a B-spline of degree 1, or a straight curve). The tessellator uses them.

These methods have default implementations in `Curve` (not straight, not periodic), which the subclasses override.

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `Line` | `LINE` | `pnt: CartesianPoint`, `dir: Vector` | C(t) = pnt + t · dir. Unbounded; the edge's vertices trim it. |
| `Conic` (abstract) | `CONIC` | `position: Axis2Placement3D` | Holds the local frame common to circles and ellipses. |
| `Circle` | `CIRCLE` | `radius` | C(t) = c + r (cos t · x + sin t · y) in the position frame. |
| `Ellipse` | `ELLIPSE` | `semiAxis1`, `semiAxis2` | C(t) = c + a cos t · x + b sin t · y. `parameterOf`: t = atan2(y / b, x / a) of the local coordinates. |
| `BSplineCurve` (abstract) | `B_SPLINE_CURVE` | `degree`, `controlPointsList`, `curveForm`, `closedCurve`, `selfIntersect` | Holds the control points and the degree. |
| `BSplineCurveWithKnots` | `B_SPLINE_CURVE_WITH_KNOTS` | `knotMultiplicities`, `knots`, `knotSpec` | Expands the knots by their multiplicities into U = (u_0 … u_m), and evaluates the curve with de Boor's algorithm over [u_p, u_{m−p}]. `parameterOf` searches the closest point: 8 samples per knot span, then golden-section search. The constructor rejects knots that do not fit the control points. |
| `RationalBSplineCurveWithKnots` | complex instance `(… B_SPLINE_CURVE_WITH_KNOTS … RATIONAL_B_SPLINE_CURVE …)` | `weightsData` | NURBS. Evaluates in homogeneous coordinates and divides by the weight. It is built from a `ComplexRecord` (see `static-structure.md` §5.3). |
| `SurfaceCurve` | `SURFACE_CURVE` | `curve3d: Curve`, `associatedGeometry`, `masterRepresentation` | A curve on surfaces. Only `curve3d` is used: every `Curve` method delegates to it. The pcurves in `associatedGeometry` are not read (FR-1.5). |
| `SeamCurve` | `SEAM_CURVE` | (same as `SurfaceCurve`) | The seam edge of a closed surface. Behaves like `SurfaceCurve`. |

Because `SurfaceCurve` delegates to its 3D curve, an `EdgeCurve` treats wrapped curves (Open CASCADE files) and bare curves (`sldprt2step` files) the same way (FR-1.4).

## 4. Geometry: surfaces

`Surface` defines `Vec3 evaluate(double u, double v)` and `Vec3 normal(double u, double v)`. Rendering uses them for depth display (FR-3.3), and they are needed to orient faces. `double distanceTo(Vec3 p)` returns the distance from a point to the surface; the consistency tests use it to check that the vertices of a face lie on its surface.

For silhouette lines (`render.Silhouettes`), a surface also gives `double[] parameterOf(Vec3 p)`, the parameters (u, v) of a point on it (u in [0, period) if periodic); `double period()`, the period of u (0 if not periodic, 2π for a cylinder); and `double[] silhouetteRulings(Vec3 toViewer)`, the values of u whose rulings (lines of constant u) are silhouettes seen from that direction, where the normal is perpendicular to it. The default is none, which is right for a plane. A cylinder returns u = atan2(−(x · d), y · d) and u + π, or none when d is parallel to its axis. A cone will return rulings in the same way; a torus has silhouette curves rather than rulings, and will need another method.

For hidden lines (`render.HiddenLines`), a surface gives `double[] intersect(Vec3 origin, Vec3 direction)`: the parameters t, in increasing order, of the points origin + t · direction where the line meets the surface. A plane gives one point, or none if the line is parallel to it. A cylinder gives the roots of a quadratic (none, one for a tangent line, or two), and none for a line parallel to its axis, even one that lies on the surface. The default is none, so that a surface type without it hides nothing.

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ElementarySurface` (abstract) | `ELEMENTARY_SURFACE` | `position: Axis2Placement3D` | Holds the local frame. |
| `Plane` | `PLANE` | — | S(u, v) = o + u · x + v · y. Normal: z. No silhouette. |
| `CylindricalSurface` | `CYLINDRICAL_SURFACE` | `radius` | S(u, v) = o + r (cos u · x + sin u · y) + v · z. Two silhouette rulings, except along the axis. |
| `ConicalSurface` | `CONICAL_SURFACE` | `radius`, `semiAngle` | S(u, v) = o + (r + v tan α)(cos u · x + sin u · y) + v · z. The angle is in radians (the files declare radian as the plane-angle unit). |
| `ToroidalSurface` | `TOROIDAL_SURFACE` | `majorRadius`, `minorRadius` | S(u, v) = o + (R + r cos v)(cos u · x + sin u · y) + r sin v · z. |

## 5. Geometry: solid

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `ManifoldSolidBrep` | `MANIFOLD_SOLID_BREP` | `outer: ClosedShell` | The solid. This is the root of the topology tree, and every file in the dataset has exactly one. |

## 6. Topology

```plantuml
@startuml
set separator none
hide empty members
skinparam classAttributeIconSize 0
skinparam packageStyle rectangle

package "step.model" {
  abstract class TopologicalRepresentationItem {
    + {abstract} children() : List<TopologicalRepresentationItem>
    + collect(type : Class<T>) : List<T>
  }
  abstract class Vertex {
    + {abstract} point() : Vec3
  }
  class VertexPoint
  abstract class Edge {
    + {abstract} start() : Vertex
    + {abstract} end() : Vertex
  }
  class EdgeCurve {
    - sameSense : boolean
    + parameterRange() : double[]
    + isClosed() : boolean
    + hasCurve() : boolean
  }
  class OrientedEdge {
    - orientation : boolean
  }
  abstract class Loop
  class EdgeLoop
  class FaceBound {
    - orientation : boolean
  }
  class FaceOuterBound
  abstract class Face
  abstract class FaceSurface
  class AdvancedFace {
    - sameSense : boolean
  }
  abstract class ConnectedFaceSet
  class ClosedShell

  class ManifoldSolidBrep <<see section 5>>
  class CartesianPoint <<see section 2>>
  abstract class Curve <<see section 3>>
  abstract class Surface <<see section 4>>
}

TopologicalRepresentationItem <|-- Vertex
Vertex <|-- VertexPoint
TopologicalRepresentationItem <|-- Edge
Edge <|-- EdgeCurve
Edge <|-- OrientedEdge
TopologicalRepresentationItem <|-- Loop
Loop <|-- EdgeLoop
TopologicalRepresentationItem <|-- FaceBound
FaceBound <|-- FaceOuterBound
TopologicalRepresentationItem <|-- Face
Face <|-- FaceSurface
FaceSurface <|-- AdvancedFace
TopologicalRepresentationItem <|-- ConnectedFaceSet
ConnectedFaceSet <|-- ClosedShell

ManifoldSolidBrep --> "1" ClosedShell : outer
ClosedShell --> "1..*" AdvancedFace : cfsFaces
AdvancedFace --> "1..*" FaceBound : bounds
FaceBound --> "1" EdgeLoop : bound
EdgeLoop --> "1..*" OrientedEdge : edgeList
OrientedEdge --> "1" EdgeCurve : edgeElement
EdgeCurve --> "1" Vertex : edgeStart
EdgeCurve --> "1" Vertex : edgeEnd
VertexPoint --> "1" CartesianPoint : vertexGeometry
EdgeCurve --> "0..1" Curve : edgeGeometry
AdvancedFace --> "0..1" Surface : faceGeometry
@enduml
```

The topological classes form a **Composite**: `TopologicalRepresentationItem.children()` returns the sub-elements, and leaf elements (vertices) return an empty list. The structure tree view of FR-3.1 and model-wide traversal use this. `collect(Class<T> type)` walks the tree below an item and returns the distinct items of a type, each once, even when it is shared: for example, `shell.collect(EdgeCurve.class)` returns every edge of a shell once, although two faces use it.

`Vertex` declares `Vec3 point()`, although in STEP only the subtype `VERTEX_POINT` has a location. Edges and the renderer can then use any vertex without a cast.

| Class | STEP entity | Attributes | `children()` | Overview |
| --- | --- | --- | --- | --- |
| `VertexPoint` | `VERTEX_POINT` | `vertexGeometry: CartesianPoint` | — | A vertex. |
| `Edge` (abstract) | `EDGE` | — | — | Declares `start()` and `end()`. |
| `EdgeCurve` | `EDGE_CURVE` | `edgeStart`, `edgeEnd`, `edgeGeometry: Curve`, `sameSense` | start, end | An edge, with its geometry trimmed by the two vertices. If `sameSense` is false, the edge runs against the curve's direction. If `edgeStart == edgeEnd`, the edge is closed (a full circle, FR-1.4). `parameterRange()` returns the parameters {t0, t1} at which the curve passes the start and end vertex, in the direction of the edge (see below). The curve is `null` if its type is not supported; `hasCurve()` tells. |
| `OrientedEdge` | `ORIENTED_EDGE` | `edgeElement: EdgeCurve`, `orientation` | edge | An edge used in a loop, possibly reversed. Its `start()` and `end()` are derived: they are the `*` attributes in the file, and are swapped when `orientation` is false. |
| `EdgeLoop` | `EDGE_LOOP` | `edgeList: List<OrientedEdge>` | edges | A closed chain of oriented edges. |
| `FaceBound` | `FACE_BOUND` | `bound: EdgeLoop`, `orientation` | loop | One boundary of a face. If `orientation` is false, the loop is used reversed. |
| `FaceOuterBound` | `FACE_OUTER_BOUND` | (same as `FaceBound`) | loop | Marks the outer boundary. Only `sldprt2step` files use it (FR-1.4). |
| `AdvancedFace` | `ADVANCED_FACE` | `bounds: List<FaceBound>`, `faceGeometry: Surface`, `sameSense` | bounds | A face: part of a surface, bounded by its loops. If `sameSense` is false, the face's outward normal is opposite to the surface normal. The surface is `null` if its type is not supported. |
| `ClosedShell` | `CLOSED_SHELL` | `cfsFaces: List<AdvancedFace>` | faces | The closed boundary of the solid. |

**Parameter range of an edge.** `EdgeCurve.parameterRange()` returns {t0, t1} with C(t0) at the start vertex and C(t1) at the end vertex. The range increases when `sameSense` is true and decreases when it is false. On a line, t0 and t1 are simply the parameters of the two vertices. On a periodic curve, t1 is shifted by whole periods so that the range runs the right way round: a circle arc with `sameSense` true runs counterclockwise about the circle's axis from the start vertex to the end vertex, and a closed edge covers one full period. Turning an edge into points for drawing is not part of the model; it is done by `render.EdgeTessellator` (see `static-structure.md` §6).
| `ManifoldSolidBrep` | (see section 5) | | shell | |

## 7. Representation

| Class | STEP entity | Attributes | Overview |
| --- | --- | --- | --- |
| `Representation` | `REPRESENTATION` | `items`, `contextOfItems` | A container for representation items. The context (a complex instance holding units and tolerance) is not modeled. Length units are assumed to be mm, as declared in every file of the dataset. |
| `AdvancedBrepShapeRepresentation` | `ADVANCED_BREP_SHAPE_REPRESENTATION` | (same) | The entry point: its `items` contain the `ManifoldSolidBrep`. |

Product-structure entities (`PRODUCT`, `PRODUCT_DEFINITION`, …), contexts, and units are not modeled. They carry no geometry.

## 8. Visitor

*Planned; not implemented yet.*

`StepEntity.accept(EntityVisitor v)` calls the `visit` method for the entity's concrete type (double dispatch). `EntityVisitor` declares one `visit` method per concrete class. `EntityVisitorAdapter` implements them all with empty bodies, so a visitor can override only the ones it needs.

New operations over the model can then be added as visitors without changing the entity classes. Examples:

- statistics (counts by type);
- the structure tree of FR-3.1;
- export for debugging.
