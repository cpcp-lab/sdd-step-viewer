package step.p21;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class Part21ReaderTest {

    private static final double EPS = 1e-12;

    /** Header of the slotted rib bracket (part_f47a1e15...), as written by Open CASCADE. */
    static final String HEADER =
        "ISO-10303-21;\n"
        + "HEADER;\n"
        + "FILE_DESCRIPTION(('FreeCAD Model'),'2;1');\n"
        + "FILE_NAME('Open CASCADE Shape Model','2026-10-17T16:08:23',('FreeCAD'),(\n"
        + "    'FreeCAD'),'Open CASCADE STEP processor 7.6','FreeCAD','Unknown');\n"
        + "FILE_SCHEMA(('AUTOMOTIVE_DESIGN { 1 0 10303 214 1 1 1 1 }'));\n"
        + "ENDSEC;\n";

    static String file(String data) {
        return HEADER + "DATA;\n" + data + "\nENDSEC;\nEND-ISO-10303-21;\n";
    }

    static Part21File parse(String text) throws IOException {
        return new Part21Reader().read(new StringReader(text));
    }

    @Test
    public void header() throws IOException {
        Header h = parse(file("")).getHeader();
        assertEquals(Arrays.asList("FreeCAD Model"), h.getDescription());
        assertEquals("Open CASCADE Shape Model", h.getFileName());
        assertEquals("2026-10-17T16:08:23", h.getTimeStamp());
        assertEquals("Open CASCADE STEP processor 7.6", h.getPreprocessorVersion());
        assertEquals("FreeCAD", h.getOriginatingSystem());
        assertEquals(Arrays.asList("AUTOMOTIVE_DESIGN { 1 0 10303 214 1 1 1 1 }"), h.getSchemaNames());
        assertEquals(Arrays.asList("FILE_DESCRIPTION", "FILE_NAME", "FILE_SCHEMA"), h.entryNames());
    }

    @Test
    public void emptyDataSection() throws IOException {
        assertEquals(0, parse(file("")).size());
    }

    @Test
    public void simpleInstance() throws IOException {
        Part21File f = parse(file("#187 = CYLINDRICAL_SURFACE('',#188,7.);"));
        assertEquals(1, f.size());
        SimpleRecord r = f.get(187).asSimple();
        assertEquals(187, r.getId());
        assertEquals("CYLINDRICAL_SURFACE", r.getTypeName());
        assertEquals("CYLINDRICAL_SURFACE", r.key());
        assertEquals(3, r.paramCount());
        assertEquals("", r.param(0).asString());
        assertEquals(188, r.param(1).asReference());
        assertEquals(7.0, r.param(2).asDouble(), EPS);
        assertNull(f.get(188)); // references are not resolved or checked
    }

    @Test
    public void allParameterKinds() throws IOException {
        Part21File f = parse(file(
            "#1 = X(2, -0.5, 'a''b', .T., #9, $, *, (1,(2,3)), LENGTH_MEASURE(1.E-07), ());"));
        SimpleRecord r = f.get(1).asSimple();
        assertEquals(10, r.paramCount());
        assertEquals(2, r.param(0).asInt());
        assertEquals(-0.5, r.param(1).asDouble(), EPS);
        assertEquals("a'b", r.param(2).asString());
        assertTrue(r.param(3).asBoolean());
        assertEquals(9, r.param(4).asReference());
        assertTrue(r.param(5).isUnset());
        assertTrue(r.param(6).isDerived());
        assertEquals(3, r.param(7).asList().get(1).asList().get(1).asInt());
        assertEquals("LENGTH_MEASURE", ((TypedParam) r.param(8)).getTypeName());
        assertEquals(1.0E-7, r.param(8).asDouble(), 1e-20);
        assertEquals(0, r.param(9).asList().size());
    }

    @Test
    public void orientedEdgeWithDerivedAttributes() throws IOException {
        SimpleRecord r = parse(file("#893 = ORIENTED_EDGE('',*,*,#716,.T.);")).get(893).asSimple();
        assertTrue(r.param(1).isDerived());
        assertTrue(r.param(2).isDerived());
        assertEquals(716, r.param(3).asReference());
        assertTrue(r.param(4).asBoolean());
    }

    /** A rational B-spline curve from the slotted rib bracket, with its original line breaks. */
    @Test
    public void complexInstance() throws IOException {
        String text =
            "#830 = ( BOUNDED_CURVE() B_SPLINE_CURVE(2,(#831,#832,#833,#834,#835,#836\n"
            + ",#837),.UNSPECIFIED.,.T.,.F.) B_SPLINE_CURVE_WITH_KNOTS((1,2,2,2,2,1),(\n"
            + "    -2.094395102393,0.,2.094395102393,4.188790204786,6.28318530718,\n"
            + "8.377580409573),.UNSPECIFIED.) CURVE() GEOMETRIC_REPRESENTATION_ITEM() \n"
            + "RATIONAL_B_SPLINE_CURVE((1.,0.5,1.,0.5,1.,0.5,1.)) REPRESENTATION_ITEM(\n"
            + "  '') );";
        InstanceRecord rec = parse(file(text)).get(830);
        ComplexRecord c = rec.asComplex();
        assertEquals(Arrays.asList("BOUNDED_CURVE", "B_SPLINE_CURVE", "B_SPLINE_CURVE_WITH_KNOTS", "CURVE",
            "GEOMETRIC_REPRESENTATION_ITEM", "RATIONAL_B_SPLINE_CURVE", "REPRESENTATION_ITEM"), c.typeNames());
        assertEquals("BOUNDED_CURVE+B_SPLINE_CURVE+B_SPLINE_CURVE_WITH_KNOTS+CURVE"
            + "+GEOMETRIC_REPRESENTATION_ITEM+RATIONAL_B_SPLINE_CURVE+REPRESENTATION_ITEM", c.key());
        assertTrue(c.hasType("RATIONAL_B_SPLINE_CURVE"));
        assertFalse(c.hasType("LINE"));

        SimpleRecord bspline = c.part("B_SPLINE_CURVE");
        assertEquals(830, bspline.getId());
        assertEquals(2, bspline.param(0).asInt());
        assertEquals(7, bspline.param(1).asList().size());
        assertEquals(837, bspline.param(1).asList().get(6).asReference());
        assertEquals("UNSPECIFIED", bspline.param(2).asEnum());

        List<Parameter> knots = c.part("B_SPLINE_CURVE_WITH_KNOTS").param(1).asList();
        assertEquals(6, knots.size());
        assertEquals(-2.094395102393, knots.get(0).asDouble(), EPS);

        List<Parameter> weights = c.part("RATIONAL_B_SPLINE_CURVE").param(0).asList();
        assertEquals(0.5, weights.get(1).asDouble(), EPS);
        assertEquals(0, c.part("CURVE").paramCount());
        assertEquals("", c.part("REPRESENTATION_ITEM").param(0).asString());
    }

    @Test(expected = Part21Exception.class)
    public void missingPartOfComplexInstance() throws IOException {
        parse(file("#1 = ( A() B() );")).get(1).asComplex().part("C");
    }

    @Test(expected = Part21Exception.class)
    public void simpleRecordIsNotComplex() throws IOException {
        parse(file("#1 = A();")).get(1).asComplex();
    }

    @Test
    public void typeNameAndParenthesisOnDifferentLines() throws IOException {
        // Open CASCADE writes e.g. "REPRESENTATION_CONTEXT\n('Context #1', ...)"
        Part21File f = parse(file("#1 = ( GEOMETRIC_REPRESENTATION_CONTEXT(3) REPRESENTATION_CONTEXT\n"
            + "('Context #1','3D Context with UNIT and UNCERTAINTY') );"));
        assertEquals("Context #1", f.get(1).asComplex().part("REPRESENTATION_CONTEXT").param(0).asString());
    }

    @Test
    public void compactAndSpacedStylesGiveTheSameRecord() throws IOException {
        String compact = parse(file("#27=EDGE_CURVE('',#24,#26,#22,.T.);")).get(27).toString();
        String spaced = parse(file("#27 = EDGE_CURVE( '' ,#24 ,\n   #26, #22 ,.T. ) ;")).get(27).toString();
        assertEquals(compact, spaced);
        assertEquals("#27=EDGE_CURVE('',#24,#26,#22,.T.)", compact);
    }

    @Test
    public void fileOrderAndFindByType() throws IOException {
        Part21File f = parse(file("#3 = A(); #1 = B(); #2 = ( A() C() ); #10 = A();"));
        assertEquals(Arrays.asList(3, 1, 2, 10), Arrays.asList(f.ids().toArray()));
        List<InstanceRecord> as = f.findByType("A");
        assertEquals(3, as.size());
        assertEquals(3, as.get(0).getId());
        assertEquals(2, as.get(1).getId());
        assertEquals(1, f.findByType("C").size());
        assertEquals(0, f.findByType("D").size());
    }

    @Test
    public void lineOfRecord() throws IOException {
        Part21File f = parse(file("#1 = A();\n\n#2 = B();"));
        int base = HEADER.split("\n").length + 1; // DATA; is on this line
        assertEquals(base + 1, f.get(1).getLine());
        assertEquals(base + 3, f.get(2).getLine());
    }

    @Test
    public void dataSectionWithParameters() throws IOException {
        Part21File f = parse(HEADER + "DATA('a',('b'));\n#1 = A();\nENDSEC;\nEND-ISO-10303-21;");
        assertEquals(1, f.size());
    }
}
