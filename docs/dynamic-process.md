# Dynamic Process: Loading a STEP File into the Model

This document describes how a `geometry.step` file is turned into `step.model` entities, step by step. It uses the classes of `static-structure.md`, and covers requirements FR-1.1 to FR-1.5.

## 1. Overview

Loading has two phases:

1. **Parsing** (`step.p21`): the text is turned into untyped records (`Part21File`).
2. **Building** (`step.build`): the records are turned into typed entities (`StepModel`).

The two phases are shown in separate diagrams. In phase 1, the reader reads the tokens one by one and stores a record for each instance:

```plantuml
@startuml
hide footbox
participant "caller" as C
box "step.p21"
participant "Part21Reader" as R
participant "Lexer" as L
participant "Part21File" as F
end box

C -> R : read(file)
activate R
R -> L ** : new(reader)
loop until END-ISO-10303-21
  R -> L : nextToken()
  L --> R : Token
  R -> R : parse header entry / instance
  R -> F : add(InstanceRecord)
end
R --> C : Part21File
deactivate R
@enduml
```

In phase 2, the builder starts from each root and resolves the references depth-first. `Part21File` is the result of phase 1:

```plantuml
@startuml
hide footbox
participant "caller" as C
box "step.p21"
participant "Part21File" as F
end box
box "step.build"
participant "ModelBuilder" as M
participant "EntityFactory" as EF
end box

C -> M : build(part21File)
activate M
M -> F : findByType("ADVANCED_BREP_SHAPE_REPRESENTATION")
F --> M : root ids
loop for each root id
  M -> M : resolve(id, expected)
  activate M
  alt already in cache
    M -> M : return cached entity
  else skipped before
    M -> M : return null
  else not yet built
    M -> F : get(id)
    F --> M : InstanceRecord
    M -> EF : get(record.key())
    EF --> M : EntityBuilder or null
    ref over M : build or skip the record\n(next diagram)
  end
  deactivate M
end
M --> C : StepModel
deactivate M
@enduml
```

The record is then built if `EntityFactory` has a builder for it, and skipped otherwise. A builder resolves the references of its entity with `resolve`, which is how the entities are built depth-first:

```plantuml
@startuml
hide footbox
box "step.build"
participant "ModelBuilder" as M
participant "EntityBuilder" as B
participant "SkipPolicy" as SP
end box

[-> M : (inside resolve,\nwith the record\nand the builder)
activate M
alt builder found
  M -> B : build(record, this)
  activate B
  loop for each referenced attribute
    B -> M : resolve(refId, expected)
    note right : recursive (depth-first)
    M --> B : entity or null
  end
  B --> M : entity or null
  deactivate B
  alt entity != null
    M -> M : put in cache, type check
  else null (a part it needs was skipped)
    M -> M : add id to skipped
  end
else no builder
  M -> M : skip(record)
  activate M
  M -> M : add id to skipped
  M -> SP : warns(record)
  note right : false for pcurve types,\ntrue otherwise
  SP --> M : boolean
  opt true
    M -> M : add a warning
  end
  deactivate M
end
deactivate M
@enduml
```

The diagrams of this document are written in PlantUML. GitHub and the default Markdown preview of VS Code do not render them; use a PlantUML extension (e.g. *PlantUML* by jebbs for VS Code) or the PlantUML server to view them.

A caller typically writes:

```java
Part21File file = new Part21Reader().read(new File(path));
StepModel model = new ModelBuilder().build(file);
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
#21 = CYLINDRICAL_SURFACE('',#20,5.);
```

becomes `SimpleRecord(21, "CYLINDRICAL_SURFACE", [StringParam(""), ReferenceParam(20), NumberParam(5.0)])`. (The examples of this document are taken from the synthetic test files in `src/test/resources/step/`; this one is from `cylinder-occ.step`.)

### 2.4 States of the reader

`Part21Reader` is a recursive-descent parser: it has no state variable. Its state is the place in the grammar that it has reached, that is, the method that is running and the point within it. Each transition consumes one or more tokens; `Lexer.peek()` gives one token of look-ahead where the next state depends on a token that is not consumed yet (e.g. an empty parameter list, or a second data section). The following diagrams show these implicit states.

The first diagram covers the whole file. The header and data sections are shown as single states; what the reader does inside them is written in the state. "params" stands for the parameter-list machine of the second diagram.

```plantuml
@startuml
hide empty description
state "Expecting the signature" as Signature
state "Header section" as HeaderSection
HeaderSection : entry / header = new Header()
HeaderSection : on KEYWORD ( params ) ;\n  / header.put(name, params)
state "Expecting DATA" as ExpectData
state "Data section" as DataSection
DataSection : on #n = KEYWORD ( params ) ;\n  / file.add(SimpleRecord)
DataSection : on #n = ( KEYWORD ( params ) ... ) ;\n  / file.add(ComplexRecord)
state "After a data section" as AfterData
state "Expecting the final ;" as Ending
state "Failed" as Failed

[*] --> Signature : read()
Signature --> HeaderSection : ISO-10303-21 ;\nHEADER ;
HeaderSection --> ExpectData : ENDSEC ;\n/ new Part21File(header)
ExpectData --> DataSection : DATA [ ( params ) ] ;
DataSection --> AfterData : ENDSEC ;
AfterData --> DataSection : DATA [ ( params ) ] ;
AfterData --> Ending : END-ISO-10303-21
Ending --> [*] : ; / return the file
Failed --> [*] : throw Part21Exception

note right of Failed
  Reached from any state
  on a token that the state
  does not accept, or on a
  duplicate id (file.add).
end note
@enduml
```

The second diagram is the parameter-list machine (`parseParamsUntilRParen` and `parseParam`). It is entered after the opening `(` has been consumed, and it returns the list when it consumes the closing `)`. A nested list (`(`) or a typed parameter (`KEYWORD (`) enters the machine again, so the nesting depth is kept on the Java call stack; this is why the reader is a recursive-descent parser rather than a finite state machine.

```plantuml
@startuml
hide empty description
state "Expecting a value or )" as First
state "Expecting a value" as Value
state "After a value" as After
state "Nested list" as Nested : (the parameter-list machine, again)
state "Typed parameter" as Typed : KEYWORD ( value )

[*] --> First
First --> [*] : ) / return []
First --> Value : [next is not )]
Value --> After : INTEGER, REAL, STRING,\nENUMERATION, #n, $, *\n/ add the parameter
Value --> Nested : (
Nested --> After : / add ListParam
Value --> Typed : KEYWORD (
Typed --> After : ) / add TypedParam
After --> Value : ,
After --> [*] : ) / return the list
@enduml
```

The following minimal file has a header, a data section with two simple instances and one complex instance, and the end mark:

```
ISO-10303-21;
HEADER;
FILE_DESCRIPTION((''),'2;1');
FILE_NAME('cube','2026-12-07',(''),(''),'','','');
FILE_SCHEMA(('AUTOMOTIVE_DESIGN'));
ENDSEC;
DATA;
#1 = CARTESIAN_POINT('',(0.,0.,0.));
#2 = DIRECTION('',(0.,0.,1.));
#3 = ( LENGTH_UNIT() NAMED_UNIT(*) SI_UNIT(.MILLI.,.METRE.) );
ENDSEC;
END-ISO-10303-21;
```

The reader goes through these states while it reads the file:

| Tokens | State after them | Action |
| --- | --- | --- |
| (start) | Expecting the signature | `lexer = new Lexer(reader)` |
| `ISO-10303-21 ;` `HEADER ;` | Header section | `new Header()` |
| `FILE_DESCRIPTION ( ('') , '2;1' ) ;` | Header section | `header.put("FILE_DESCRIPTION", …)`. The list `('')` enters the parameter-list machine once more. |
| `FILE_NAME ( … ) ;`, `FILE_SCHEMA ( … ) ;` | Header section | Two more entries, in the same way. |
| `ENDSEC ;` | Expecting DATA | `new Part21File(header)` |
| `DATA ;` | Data section | |
| `#1 = CARTESIAN_POINT ( '' , (0.,0.,0.) ) ;` | Data section | `file.add(SimpleRecord(1, "CARTESIAN_POINT", …))`. The coordinate list is a nested list. |
| `#2 = DIRECTION ( … ) ;` | Data section | The same as `#1`. |
| `#3 = ( LENGTH_UNIT ( ) NAMED_UNIT ( * ) SI_UNIT ( .MILLI. , .METRE. ) ) ;` | Data section | `file.add(ComplexRecord(3, [three parts]))`. For `LENGTH_UNIT ( )`, the parameter-list machine returns at once on the peeked `)`. |
| `ENDSEC ;` | After a data section | The next token, `END-ISO-10303-21`, is only peeked at. |
| `END-ISO-10303-21` | Expecting the final ; | No second data section follows. |
| `;` | (final) | `read` returns the `Part21File` with 3 records. |

If, for example, the `;` after `#1 = CARTESIAN_POINT(…)` were missing, the reader, in the data section, would find the token `#2` where the instance must end with `;`. It moves to "Failed" and throws `Part21Exception("expected ';' but found …", line 9)`.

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

1. **Cache.** If entity `id` has already been built, go to step 7 with the cached object. An instance that is shared by several referrers (e.g. an `EDGE_CURVE` used by two `ORIENTED_EDGE`s of adjacent faces) therefore becomes one Java object, and the topology stays connected.
2. **Skipped.** If `id` was skipped before, return `null` at once, without trying it again.
3. **Cycle check.** If `id` is already being built (it is in the in-progress set), stop with `ModelBuildException`. STEP geometry and topology contain no cycles, so a cycle means broken data.
4. **Record lookup.** Get the `InstanceRecord` from `Part21File`. If it does not exist, stop with `ModelBuildException` (dangling reference).
5. **Builder lookup.** Get the key with `record.key()`: the type name for a `SimpleRecord`, or the sorted, `+`-joined type names for a `ComplexRecord`. Then get the `EntityBuilder` registered under that key with `EntityFactory.get(key)`. If there is none, skip the instance (see 3.6) and return `null`.
6. **Build.** Mark `id` as in progress, call `builder.build(record, this)`, and unmark it. If the builder returns `null` (because a part it needs was skipped), add `id` to the skipped set and return `null`. Otherwise, store the entity in the cache.
7. **Type check and return.** If the entity is not an instance of `expected` (e.g. a `Plane` where a `Curve` is required), stop with `ModelBuildException`. Otherwise return it. The check is made on every call, for a cached entity too, since referrers may expect different types.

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

When `resolve` reaches a type that has no builder, `ModelBuilder` skips the instance, and asks `SkipPolicy.warns(record)` whether a warning is needed:

- types listed as ignored (the pcurve-related types of FR-1.5, `PCURVE_TYPES`) are skipped silently; a complex instance is silent if any of its types is;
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

### 3.8 States of the builder

Unlike `Part21Reader`, `ModelBuilder` keeps its state in fields: the file being built, the cache of built entities, the set of skipped ids, the set of ids in progress, and the warnings. They are set at the start of `build` and cleared at its end, so a builder can be used again, for one file at a time:

```plantuml
@startuml
hide empty description
state "Idle" as Idle : the fields are null
state "Building" as Building
Building : entry / set file; create the cache,\n  the skipped and in-progress sets,\n  and the warnings
Building : exit / clear the fields (finally)

[*] --> Idle : new ModelBuilder(factory, policy)
Idle --> Building : build(p21)
Building --> Idle : all roots resolved\n/ return StepModel
Building --> Idle : ModelBuildException\n/ throw it to the caller
@enduml
```

While the builder is building, each instance id is in one of the following states. The state is given by the three collections: the id is a key of the cache, a member of the skipped set, a member of the in-progress set, or none of them. `resolve(id, expected)` is the only event; what it does depends on the state of the id:

```plantuml
@startuml
hide empty description
state "Not visited" as NotVisited : in no collection
state "In progress" as InProgress : in inProgress
InProgress : do / builder.build(record, this)\n  (resolves the references)
state "Built" as Built : in cache
state "Skipped" as Skipped : in skipped
state "Failed" as Failed : the whole build stops

[*] --> NotVisited
NotVisited --> InProgress : resolve [a builder exists]
NotVisited --> Skipped : resolve [no builder]\n/ warn unless SkipPolicy\n  says it is silent;\n  return null
NotVisited --> Failed : resolve [no record]
InProgress --> Built : [entity != null]\n/ cache.put; then check the\n  type, as on a cache hit
InProgress --> Skipped : [entity == null]\n/ return null
InProgress --> Failed : resolve (a cycle),\nor an error while building
Built --> Built : resolve [entity is an expected]\n/ return the cached entity
Built --> Failed : resolve [not an expected]
Skipped --> Skipped : resolve / return null
Failed --> [*] : throw ModelBuildException
@enduml
```

- **In progress** lasts while the builder of the instance runs. The references that it resolves go through their own states in the meantime, so several ids can be in progress at once: they form the current path from the root, as in the trace of section 4. A reference back to one of them is a cycle.
- **Built** and **Skipped** are final within a build: an instance is built at most once, and a skipped instance is not tried again, nor is its warning repeated. This is what makes a shared instance one Java object (section 3.2).
- The type check is made each time the entity is returned, on the first `resolve` as well as on a cache hit. The same entity can therefore be accepted by one referrer and refused by another, whose `expected` type differs.
- A builder returns `null` when an entity that it needs was skipped, e.g. a `SURFACE_CURVE` whose 3D curve has no builder (section 3.6). The instance then becomes **Skipped** without a warning of its own; the warning was given for the instance that has no builder.

For example, in the trace of section 4, the seam `#81 EDGE_CURVE` goes from Not visited through In progress to Built when the oriented edge `#91` resolves it; when `#93` resolves it again, it is already Built, and the cached object is returned.

## 4. Example trace

The following trace follows the cylindrical face `#96` of `cylinder-occ.step`, a cylinder of radius 5 and height 10 written in the style of Open CASCADE (`src/test/resources/step/`). The shell lists the bottom face `#85`, the top face `#89`, and then this face, so the two circular edges and their vertices are already built when it is reached. Indentation shows the recursion of `resolve`.

```
resolve(#96 ADVANCED_FACE)
  resolve(#95 FACE_BOUND)
    resolve(#94 EDGE_LOOP)
      resolve(#90 ORIENTED_EDGE)                 params 1, 2 are '*' → ignored
        resolve(#44 EDGE_CURVE)                  cache hit: built with the bottom face #85
      resolve(#91 ORIENTED_EDGE)
        resolve(#81 EDGE_CURVE)
          resolve(#23 VERTEX_POINT)              cache hit (bottom face)
          resolve(#25 VERTEX_POINT)              cache hit (top face)
          resolve(#80 SEAM_CURVE)                pcurves #73, #79 not followed
            resolve(#67 LINE)
              resolve(#64 CARTESIAN_POINT)
              resolve(#66 VECTOR) → resolve(#65 DIRECTION)
      resolve(#92 ORIENTED_EDGE)
        resolve(#63 EDGE_CURVE)                  cache hit: built with the top face #89
      resolve(#93 ORIENTED_EDGE)
        resolve(#81 EDGE_CURVE)                  cache hit: the seam, built for #91 above
  resolve(#21 CYLINDRICAL_SURFACE)
    resolve(#20 AXIS2_PLACEMENT_3D)
      resolve(#17 CARTESIAN_POINT), resolve(#18 DIRECTION), resolve(#19 DIRECTION)
```

The seam `#81` is used twice by the same loop, once in each direction, and becomes one `EdgeCurve` object. The cylindrical surface `#21` is referred to by the pcurves of the three edges as well, but it is first built here, since pcurves are not followed.

The `AdvancedFace` is built only after all its bounds and its surface have been built. Within each branch, the leaves (points and directions) are built first.

## 5. Errors

| Where | Condition | Result |
| --- | --- | --- |
| Phase 1 | Bad token, unbalanced parentheses, missing `;`, missing section, duplicate id | `Part21Exception` (with the line number). Loading stops. |
| Phase 2 | Reference to an undefined id; parameter of the wrong kind; entity of the wrong type; cycle | `ModelBuildException` (with the instance id and type name). Loading stops. |
| Phase 2 | Type without a builder | Skipped (3.6). Loading continues, with a warning unless the type is listed as ignored. |
