# Requirements: STEP 3D Object Viewer

## 1. Purpose

Implement a 3D object viewer in Java as an exercise in object-oriented design. 
The design takes the STEP standard (ISO 10303) and similar standards as a reference, and puts inheritance, polymorphism, and design patterns into practice.
Development is specification-driven: the requirements and the design documents in `docs/` are written first, and the implementation and tests are derived from them and checked against them.

## 2. Scope

- The viewer handles the [**OrlaMechCAD-Nano** dataset](https://huggingface.co/datasets/OrlaLabs/OrlaMechCAD-Nano) (should be put as `OrlaMechCAD-Nano/`): 14 mechanical components. Each component has one STEP solid (`parts/<part_id>/geometry.step`) and one 2D drawing (`drawings/<drawing_id>/drawing.dxf`).
- The STEP files to support are the ones in this dataset. They are AP214 B-rep files. The entity types they use are listed in `.steering/2026-12-05-0_survey.md`, section 4.
- Out of scope:
  - editing or saving STEP files;
  - STEP files from outside the dataset;
  - rendering DWG and PDF files.

## 3. Functional requirements

### FR-1. Load STEP files

- FR-1.1. Read any `geometry.step` file in the dataset, in ISO 10303-21 format (HEADER and DATA sections, `#n = …` entity instances, and references between instances).
- FR-1.2. Support complex instances, written as `(TYPE_A(…) TYPE_B(…) …)`. Examples are rational B-spline curves and representation contexts.
- FR-1.3. Build an in-memory model of the solid from the entities. The model contains:
  - **Topology:** `MANIFOLD_SOLID_BREP`, `CLOSED_SHELL`, `ADVANCED_FACE`, `FACE_BOUND` / `FACE_OUTER_BOUND`, `EDGE_LOOP`, `ORIENTED_EDGE`, `EDGE_CURVE`, and `VERTEX_POINT`.
  - **Curves:** `LINE`, `CIRCLE`, `ELLIPSE`, and B-spline curves (non-rational and rational), including curves wrapped in `SURFACE_CURVE` / `SEAM_CURVE`.
  - **Surfaces:** `PLANE`, `CYLINDRICAL_SURFACE`, `CONICAL_SURFACE`, and `TOROIDAL_SURFACE`.
  - **Placement:** `CARTESIAN_POINT`, `DIRECTION`, `VECTOR`, and `AXIS2_PLACEMENT_3D`.
- FR-1.4. Accept both encoding styles found in the dataset (Open CASCADE and `sldprt2step` exporters): edge curves with or without a `SURFACE_CURVE` / `SEAM_CURVE` wrapper, `FACE_OUTER_BOUND` as well as `FACE_BOUND`, closed edges whose start and end vertices coincide, and arbitrary whitespace and line breaks in instances.
- FR-1.5. Skip entities that are not in the model of FR-1.3, and continue loading without failing:
  - **Ignored for now:** pcurves (2D curves in face parameter space). This means `PCURVE`, `DEFINITIONAL_REPRESENTATION`, the 2D geometry they hold, and their parametric representation contexts. From `SURFACE_CURVE` / `SEAM_CURVE`, use only the 3D curve. Skip these silently, without warnings. Support for pcurves may be added later.
  - **Unsupported types:** skip any other unknown entity type and report it as a warning.
- FR-1.6. Let the user select a component from the dataset by part ID or drawing number.

### FR-2. Visualize projections from multiple viewpoints

- FR-2.1. Show orthographic projections of the solid's edges in the standard views: FRONT, TOP, RIGHT, and ISOMETRIC.
- FR-2.2. Arrange the FRONT, TOP, and RIGHT views in third-angle projection, as on the dataset's drawing sheets.
- FR-2.3. Let the user rotate the view to any direction, and zoom and pan.
- FR-2.4. Draw curved edges (circles, ellipses, and B-splines) by sampling them at a resolution that the user can adjust.
- FR-2.5. Let the user align each component's solid with its drawing (see section 5, "Coordinate frames"):
  - FR-2.5.1. The user sets one **model orientation** per component: a rotation of the solid that defines the FRONT view direction and the up direction. The TOP, RIGHT, and ISOMETRIC views follow from this orientation by the third-angle convention. They are not adjusted separately.
  - FR-2.5.2. The rotation can be any angle, because some solids are tilted relative to their body axes (e.g. about 4.8° for the slotted rib bracket). For convenience, the user can first pick one of the 24 axis-aligned orientations and then fine-tune it.
  - FR-2.5.3. The user sets the **scale** (by default, the sheet's view scale) and a **translation** of each view on the sheet.
  - FR-2.5.4. The user can adjust all of these values both interactively (mouse) and numerically (input fields).
  - FR-2.5.5. The alignment of each component is saved to a file and loaded again the next time the component is opened.
  - FR-2.5.6. The free view rotation, zoom, and pan of FR-2.3 do not change the saved alignment.

### FR-3. Visualize composition, depth, and overlap

- FR-3.1. Show how the solid is built: the hierarchy solid → shell → faces → loops → edges → vertices, and each face's surface type, for example as a tree. Selecting an element highlights it in the view.
- FR-3.2. Distinguish visible edges from hidden edges in each view, for example with solid and dashed lines.
- FR-3.3. Show the depth arrangement of faces along the view direction, for example as depth-ordered filled faces or depth shading.
- FR-3.4. Show where faces or edges overlap in a projection, i.e. where elements at different depths project onto the same region.

## 4. Non-functional requirements

### NFR-1. Classic Java

- NFR-1.1. Write the viewer in a classic Java style based on J2SE 5.0. Generics, the enhanced `for` loop, `enum`, and annotations (including `@Override`) are used. Strict conformance to Java 5 is not required: the code is compiled with `javac --release 8`.
- NFR-1.2. As a rule, avoid later language features: lambdas, streams, `var`, try-with-resources, the diamond operator, switch on `String`, records, and similar.
- NFR-1.3. As a rule, prefer the classic APIs. For example, use `java.io` rather than `java.nio.file`, and use AWT/Swing (Java 2D) for the user interface.

### NFR-2. Conformance with the DXF drawings

- NFR-2.1. For each component, the viewer's FRONT, TOP, RIGHT, and ISOMETRIC projections of the STEP solid must agree with the edges of the matching view in `drawing.dxf`. Agreement is judged after the component's saved alignment (FR-2.5) has been applied.
- NFR-2.2. Visible and hidden edges must match the DXF layers `VIEW_<view>_VISIBLE` and `VIEW_<view>_HIDDEN` (12 of the 14 drawings use these layers).
- NFR-2.3. Use a documented, repeatable procedure to check conformance, together with a stated tolerance.

### NFR-3. Object-oriented design (learning goals)

- NFR-3.1. **Inheritance:** model the class hierarchy on the inheritance of STEP entities, for example `RepresentationItem` → `Curve` → `Line` / `Circle` / `BSplineCurve`, and `Surface` → `Plane` / `CylindricalSurface` / ….
- NFR-3.2. **Polymorphism:** curve evaluation, surface evaluation, and projection or drawing must not branch on concrete types (no `instanceof` chains).
- NFR-3.3. **Design patterns:** apply appropriate patterns and record the reasons in the design documentation. Candidates:
  - Factory, to create entities from STEP type names;
  - Composite, for the topology hierarchy;
  - Visitor, for operations over the model;
  - Strategy, for projections;
  - Observer / MVC, to keep the views in sync.
- NFR-3.4. Separate STEP parsing, the geometric model, projection and hidden-line processing, and the user interface into distinct packages.

## 5. Notes and open questions

- **Coordinate frames (decided).** The STEP solids use the exported body's coordinate frame, while the DXF drawings use sheet coordinates at the view scale. The dataset does not contain a transform between the two:
  - The README states that drawing entities keep their drawing or block frames, and that solids and camera metadata use the exported body's frame.
  - The drawing JSON files contain only 2D information: the VIEWPORTs all look straight down (0, 0, 1), and the block transforms place blocks on the sheet.
  - The seven rendered views in `parts/*/views/` are aligned with the body axes (and the OBB axes for the isometric view), not with the drawing views.

  The alignment is therefore set by the user and saved per component (FR-2.5). Estimating it automatically, for example from OBB axes and view outlines, is a possible extension.
- **Tessellated curves in the drawings.** In the TOP / RIGHT / ISO views, the DXF files approximate curves with LWPOLYLINE segments. The NFR-2 comparison must therefore allow for this approximation.
- **Exceptions to NFR-2.2.** The chain sprocket and the access door cover plate use other layer schemes. It is not yet decided how to check them.
- **DXF reading for the check.** It is not yet decided whether the conformance check reads `drawing.dxf` automatically or is done by visual comparison. If the viewer reads it, it could also overlay the DXF `VIEW_*` edges on the projections, which would make the alignment of FR-2.5 and the NFR-2 check much easier.
- **Libraries.** It is not yet decided whether third-party libraries (e.g. for STEP or DXF parsing) are allowed. Given the learning goal, this document assumes that they are not.
