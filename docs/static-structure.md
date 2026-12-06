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

`step.p21` reads a Part 21 file into a `Part21File`: the `Header` plus one untyped record per instance (`SimpleRecord` or `ComplexRecord`), whose parameters are `Parameter` objects. The main classes are `Part21Reader`, `Lexer`, `Part21File`, `InstanceRecord`, and `Parameter`.

The class diagram and the description of each class are in **[static-structure-p21.md](static-structure-p21.md)**.

## 4. Package `step.model`: entity classes

`step.model` holds the typed entity classes. Their inheritance follows the STEP EXPRESS schema under a Java root class `StepEntity`. There are two main branches:

- **geometry:** `CartesianPoint`, `Direction`, `Axis2Placement3D`, `Curve` (`Line`, `Circle`, B-splines, …), `Surface` (`Plane`, `CylindricalSurface`, …), and `ManifoldSolidBrep`;
- **topology:** `VertexPoint`, `EdgeCurve`, `OrientedEdge`, `EdgeLoop`, `FaceBound`, `AdvancedFace`, and `ClosedShell`. They form a Composite.

Operations over the model are added through `EntityVisitor`.

The class hierarchy and the description of each class are in **[static-structure-model.md](static-structure-model.md)**.

## 5. Package `step.build`: from records to entities

### 5.1 Classes

| Class | Overview |
| --- | --- |
| `ModelBuilder` | Builds a `StepModel` from a `Part21File`. It finds each `ADVANCED_BREP_SHAPE_REPRESENTATION` and builds the entities reachable from it. References are resolved on demand: `resolve(id)` builds the referenced entity the first time and caches it. Forward references therefore need no special handling, and an instance that is shared (e.g. a vertex used by several edges) becomes one Java object. |
| `EntityFactory` | **Factory.** Maps a STEP type name (`"CIRCLE"`) to an `EntityBuilder`, through a registry `Map<String, EntityBuilder>` that is filled at start-up. Complex instances are looked up by the sorted set of their type names (see 5.2). Unknown types go to the policy of FR-1.5. |
| `EntityBuilder` (interface) | `StepEntity build(InstanceRecord r, ModelBuilder ctx)`. There is one implementation per entity type, written as an anonymous inner class, in the classic style of NFR-1 (no lambdas). Each builder reads the parameters in the order of the STEP attributes, and calls `ctx.resolve(...)` for references. |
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
