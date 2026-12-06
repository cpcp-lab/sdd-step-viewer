# Dynamic Process: Loading a STEP File into the Model

This document describes how a `geometry.step` file is turned into `step.model` entities, step by step. It uses the classes of `static-structure.md`, and covers requirements FR-1.1 to FR-1.5.

## 1. Overview

Loading has two phases:

1. **Parsing** (`step.p21`): the text is turned into untyped records (`Part21File`).
2. **Building** (`step.build`): the records are turned into typed entities (`StepModel`).

```plantuml
@startuml
hide footbox
participant "caller" as C
box "step.p21"
participant "Part21Reader" as R
participant "Lexer" as L
participant "Part21File" as F
end box
box "step.build"
participant "ModelBuilder" as M
participant "EntityFactory" as EF
participant "EntityBuilder" as B
participant "SkipPolicy" as SP
end box

== Phase 1: parsing ==
C -> R : read(file)
activate R
R -> L ** : new(reader)
loop until END-ISO-10303-21
  R -> L : nextToken()
  L --> R : Token
  R -> R : parse header entry / instance
  R -> F : put(InstanceRecord)
end
R --> C : Part21File
deactivate R

== Phase 2: building ==
C -> M : build(part21File)
activate M
M -> F : findByType("ADVANCED_BREP_SHAPE_REPRESENTATION")
F --> M : root ids
loop for each root id
  M -> M : resolve(id, expected)
  activate M
  alt already in cache
    M -> M : return cached entity
  else not yet built
    M -> F : get(id)
    F --> M : InstanceRecord
    M -> EF : lookup(key)
    EF --> M : EntityBuilder or null
    alt builder found
      M -> B : build(record, this)
      activate B
      loop for each referenced attribute
        B -> M : resolve(refId, expected)
        note right : recursive (depth-first)
        M --> B : entity or null
      end
      B --> M : new entity
      deactivate B
      M -> M : type check, put in cache
    else no builder
      M -> SP : skip(record)
      note right : silent for pcurve types,\nwarning otherwise
      SP --> M : null
    end
  end
  deactivate M
end
M --> C : StepModel
deactivate M
@enduml
```

The diagram is written in PlantUML. GitHub and the default Markdown preview of VS Code do not render it; use a PlantUML extension (e.g. *PlantUML* by jebbs for VS Code) or the PlantUML server to view it.

A caller typically writes:

```java
Part21File file = new Part21Reader().read(new File(path));
StepModel model = new ModelBuilder(EntityFactory.createDefault()).build(file);
```

## 2. Phase 1: parsing (`step.p21`)

### 2.1 Tokenizing

`Part21Reader` opens the file with `java.io.BufferedReader` and gives the character stream to `Lexer`. Each call to `Lexer.nextToken()` returns the next `Token`. The lexer:

- skips whitespace, line breaks, and `/* … */` comments. Instances can therefore be split over several lines, and spacing can vary between exporters (FR-1.4);
- recognizes these kinds of token: keywords (`CARTESIAN_POINT`, `HEADER`), instance names (`#123`), numbers (`7.`, `1.E-07`, `-0.996`), strings (`'…'`, where `''` is an escaped quote), enumerations (`.T.`, `.PCURVE_S1.`), `$`, `*`, and the punctuation `( ) , = ;`.

### 2.2 Parsing the file structure

`Part21Reader` checks the overall structure in order:

```
ISO-10303-21;
HEADER;  FILE_DESCRIPTION(…);  FILE_NAME(…);  FILE_SCHEMA(…);  ENDSEC;
DATA;    #1 = …;  #2 = …;  …  ENDSEC;
END-ISO-10303-21;
```

- The three header entries become a `Header`. `FILE_SCHEMA` gives the application protocol (AP214), and `FILE_NAME` gives the exporter.
- Each instance in DATA becomes an `InstanceRecord`, which is stored in `Part21File` under its id. A duplicate id is a syntax error.

### 2.3 Parsing one instance

After `#id =`, the next token decides the kind of instance:

| Next token | Kind | Result |
| --- | --- | --- |
| a keyword | simple instance `TYPE( params )` | `SimpleRecord(id, "TYPE", params)` |
| `(` | complex instance `( TYPE_A( … ) TYPE_B( … ) … )` | `ComplexRecord(id, [partial records])`, one partial `SimpleRecord` for each type, in the order written |

The parameters are parsed recursively into `Parameter` objects:

| Token(s) | Parameter |
| --- | --- |
| number | `NumberParam` |
| `'…'` | `StringParam` |
| `.XXX.` | `EnumParam` |
| `#n` | `ReferenceParam(n)`: only the id is stored, not resolved |
| `( … )` | `ListParam` (the elements are parsed recursively) |
| `$` | `UnsetParam` |
| `*` | `DerivedParam` |
| `KEYWORD( value )` | `TypedParam` (e.g. `LENGTH_MEASURE(1.E-07)`) |

Phase 1 does not interpret any type name and does not follow any reference. A reference to an instance that is defined later (a forward reference) is therefore not a problem here.

Example: the line

```
#187 = CYLINDRICAL_SURFACE('',#188,7.);
```

becomes `SimpleRecord(187, "CYLINDRICAL_SURFACE", [StringParam(""), ReferenceParam(188), NumberParam(7.0)])`.

## 3. Phase 2: building (`step.build`)

### 3.1 Starting point

`ModelBuilder.build(Part21File)` does not convert every record. It searches for the records of type `ADVANCED_BREP_SHAPE_REPRESENTATION`, and calls `resolve(id)` on each of them. Only the instances reachable from these roots are built. As a result:

- product-structure instances (`PRODUCT`, `PRODUCT_DEFINITION`, …) are never touched;
- pcurves are never reached, because the builders do not follow those references (see 3.4).

Both are left out without warnings, as FR-1.5 requires.

### 3.2 `resolve(id)`: building one entity

`resolve` is the core of phase 2. Builders call it for every reference, so it runs recursively and builds the entities depth-first.

```java
<T extends StepEntity> T resolve(int id, Class<T> expected)
```

1. **Cache.** If entity `id` has already been built, return the cached object. An instance that is shared by several referrers (e.g. an `EDGE_CURVE` used by two `ORIENTED_EDGE`s of adjacent faces) therefore becomes one Java object, and the topology stays connected.
2. **Cycle check.** If `id` is already being built (it is in the in-progress set), stop with `ModelBuildException`. STEP geometry and topology contain no cycles, so a cycle means broken data.
3. **Record lookup.** Get the `InstanceRecord` from `Part21File`. If it does not exist, stop with `ModelBuildException` (dangling reference).
4. **Builder lookup.** Compute the key: the type name for a `SimpleRecord`, or the sorted, `+`-joined type names for a `ComplexRecord`. Then ask `EntityFactory` for the `EntityBuilder` registered under that key.
5. **Skip or build.**
   - If there is no builder, ask `SkipPolicy` (see 3.5) and return `null`.
   - Otherwise, mark `id` as in progress, call `builder.build(record, this)`, and unmark it.
6. **Type check.** If the result is not an instance of `expected` (e.g. a `Plane` where a `Curve` is required), stop with `ModelBuildException`.
7. **Cache and return.** Store the entity in the cache and return it.

### 3.3 Inside a builder

Each `EntityBuilder` knows the attribute order of one STEP entity type. It reads the parameters in that order, and calls `resolve` for references. For example, the builder for `CYLINDRICAL_SURFACE` does the following:

```java
f.register("CYLINDRICAL_SURFACE", new EntityBuilder() {
    @Override
    public StepEntity build(InstanceRecord r, ModelBuilder ctx) {
        SimpleRecord s = r.asSimple();
        return new CylindricalSurface(s.getId(), s.param(0).asString(),
                ctx.require(s.getId(), s.param(1), Axis2Placement3D.class), s.param(2).asDouble());
    }
});
```

- `ctx.require(...)` resolves a reference that must not be skipped (see 3.6); `ctx.optional(...)` and `ctx.resolveList(...)` are used where a skipped entity is allowed.
- `asString()`, `asReference()`, and `asDouble()` are polymorphic (`Parameter` subclasses). A parameter of the wrong kind throws `Part21Exception`, which the builder reports as `ModelBuildException` with the instance id.
- An optional attribute is checked with `isUnset()`. For example, `Axis2Placement3D` falls back to (0, 0, 1) and (1, 0, 0) when `axis` or `refDirection` is `$`.
- For `ORIENTED_EDGE`, the builder ignores the two derived parameters (`*`), because `OrientedEdge.start()` and `end()` compute them.

### 3.4 Where references are deliberately not followed

The builders implement FR-1.5 by not resolving some references:

| Builder | Not resolved | Reason |
| --- | --- | --- |
| `SURFACE_CURVE`, `SEAM_CURVE` | `associated_geometry` (the list of `PCURVE`s) | pcurves are ignored. Only `curve_3d` is resolved. |
| `ADVANCED_BREP_SHAPE_REPRESENTATION` | `context_of_items` | Contexts and units are not modeled (mm and radian are assumed). |

The records of these instances are still in `Part21File`. If pcurve support is added later, only these builders need to change.

### 3.5 Complex instances

For a `ComplexRecord`, the builder reads each attribute from the partial record of the type that declares it. For a rational B-spline curve, the key is

```
B_SPLINE_CURVE+B_SPLINE_CURVE_WITH_KNOTS+BOUNDED_CURVE+CURVE+GEOMETRIC_REPRESENTATION_ITEM+RATIONAL_B_SPLINE_CURVE+REPRESENTATION_ITEM
```

and the builder reads:

- `name` from `REPRESENTATION_ITEM`;
- `degree`, `control_points_list`, `curve_form`, `closed_curve`, and `self_intersect` from `B_SPLINE_CURVE`;
- `knot_multiplicities`, `knots`, and `knot_spec` from `B_SPLINE_CURVE_WITH_KNOTS`;
- `weights_data` from `RATIONAL_B_SPLINE_CURVE`.

It then creates a `RationalBSplineCurveWithKnots`. The partial records are looked up by type name with `ComplexRecord.part("B_SPLINE_CURVE")`, so the builder does not depend on the order in which they are written.

### 3.6 Types without a builder (`SkipPolicy`)

When `resolve` reaches a type that has no builder, `SkipPolicy` decides what happens:

- types listed as ignored (the pcurve-related types of FR-1.5) are skipped silently;
- any other type is skipped, and a warning with the id and type name is added to the model.

In both cases `resolve` returns `null`, and remembers the id, so that a second reference to the same instance neither builds it again nor repeats the warning. The referring builder then handles the missing value, in one of four ways (`static-structure.md` §5.2):

- **The curve of an edge or the surface of a face** (`ctx.optional`): the edge or face is kept with a `null` curve or surface. The topology stays complete, and the viewer draws such an edge as a straight placeholder segment between its vertices, so the gap in support is visible.
- **The 3D curve of a `SURFACE_CURVE` or `SEAM_CURVE`**: the builder returns `null` itself, so the skip propagates one level up, to the edge.
- **A list element** (`ctx.resolveList`): the element is left out, and the rest of the list is kept.
- **Any other reference** (`ctx.require`): building stops with `ModelBuildException`, because the entity cannot be built without it (e.g. a vertex without its point).

Loading therefore continues instead of failing, and the viewer shows as much of the solid as it can. Once every type of FR-1.3 has a builder, only the silent case occurs for the 14 files of this dataset. In stage 2, which supports lines, circles, planes, and cylinders only, the Open CASCADE files report warnings for their ellipses, B-spline curves, cones, and tori.

### 3.7 Result

After all roots are resolved, `ModelBuilder` returns a `StepModel` that holds:

- the `ManifoldSolidBrep` (one for each file in the dataset);
- the cache, i.e. the map from id to entity (for the structure view of FR-3.1 and for debugging);
- the `Header`;
- the list of warnings.

## 4. Example trace

The following trace follows one cylindrical face of the slotted rib bracket (`part_f47a1e15…`) as it is resolved from the shell. Indentation shows the recursion of `resolve`.

```
resolve(#890 ADVANCED_FACE)
  resolve(#891 FACE_BOUND)
    resolve(#892 EDGE_LOOP)
      resolve(#893 ORIENTED_EDGE)                  params 1, 2 are '*' → ignored
        resolve(#716 EDGE_CURVE)
          resolve(#171 VERTEX_POINT) → resolve(#172 CARTESIAN_POINT)
          resolve(#717 VERTEX_POINT) → resolve(#718 CARTESIAN_POINT)
          resolve(#719 SURFACE_CURVE)              pcurves #724, #731 not followed
            resolve(#720 LINE)
              resolve(#721 CARTESIAN_POINT)
              resolve(#722 VECTOR) → resolve(#723 DIRECTION)
      resolve(#894 ORIENTED_EDGE) → … #895 EDGE_CURVE (CIRCLE #897) …
      resolve(#920 ORIENTED_EDGE)
        resolve(#870 EDGE_CURVE) → cache hit if the neighboring face was built first
      resolve(#921 ORIENTED_EDGE) → … #170 EDGE_CURVE (CIRCLE #174) …
  resolve(#187 CYLINDRICAL_SURFACE)
    resolve(#188 AXIS2_PLACEMENT_3D)
      resolve(#189 CARTESIAN_POINT), resolve(#190 DIRECTION), resolve(#191 DIRECTION)
```

The `AdvancedFace` is built only after all its bounds and its surface have been built. Within each branch, the leaves (points and directions) are built first.

## 5. Errors

| Where | Condition | Result |
| --- | --- | --- |
| Phase 1 | Bad token, unbalanced parentheses, missing `;`, missing section, duplicate id | `Part21Exception` (with the line number). Loading stops. |
| Phase 2 | Reference to an undefined id; parameter of the wrong kind; entity of the wrong type; cycle | `ModelBuildException` (with the instance id and type name). Loading stops. |
| Phase 2 | Type without a builder | Skipped (3.6). Loading continues, with a warning unless the type is listed as ignored. |
