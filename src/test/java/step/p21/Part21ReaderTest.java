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

    /** A header in the style of Open CASCADE, with a line break inside {@code FILE_NAME}. */
    static final String HEADER =
        "ISO-10303-21;\n"
        + "HEADER;\n"
        + "FILE_DESCRIPTION(('STEP Viewer test'),'2;1');\n"
        + "FILE_NAME('Open CASCADE Shape Model','2026-12-07T10:00:00',('Author'),(\n"
        + "    'Organization'),'Open CASCADE STEP processor 7.6','Test Modeler','Unknown');\n"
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
        assertEquals(Arrays.asList("STEP Viewer test"), h.getDescription());
        assertEquals("Open CASCADE Shape Model", h.getFileName());
        assertEquals("2026-12-07T10:00:00", h.getTimeStamp());
        assertEquals("Open CASCADE STEP processor 7.6", h.getPreprocessorVersion());
        assertEquals("Test Modeler", h.getOriginatingSystem());
        assertEquals(Arrays.asList("AUTOMOTIVE_DESIGN { 1 0 10303 214 1 1 1 1 }"), h.getSchemaNames());
        assertEquals(Arrays.asList("FILE_DESCRIPTION", "FILE_NAME", "FILE_SCHEMA"), h.entryNames());
    }

    @Test
    public void emptyDataSection() throws IOException {
        assertEquals(0, parse(file("")).size());
    }

    @Test
    public void simpleInstance() throws IOException {
        Part21File f = parse(file("#21 = CYLINDRICAL_SURFACE('',#20,5.);"));
        assertEquals(1, f.size());
        SimpleRecord r = f.get(21).asSimple();
        assertEquals(21, r.getId());
        assertEquals("CYLINDRICAL_SURFACE", r.getTypeName());
        assertEquals("CYLINDRICAL_SURFACE", r.key());
        assertEquals(3, r.paramCount());
        assertEquals("", r.param(0).asString());
        assertEquals(20, r.param(1).asReference());
        assertEquals(5.0, r.param(2).asDouble(), EPS);
        assertNull(f.get(20)); // references are not resolved or checked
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
        SimpleRecord r = parse(file("#91 = ORIENTED_EDGE('',*,*,#81,.T.);")).get(91).asSimple();
        assertTrue(r.param(1).isDerived());
        assertTrue(r.param(2).isDerived());
        assertEquals(81, r.param(3).asReference());
        assertTrue(r.param(4).asBoolean());
    }

    /**
     * A rational B-spline curve: a full circle made of four quarter arcs, with line breaks
     * inside the instance as Open CASCADE writes them.
     */
    @Test
    public void complexInstance() throws IOException {
        String text =
            "#30 = ( BOUNDED_CURVE() B_SPLINE_CURVE(2,(#31,#32,#33,#34,#35,#36,#37,\n"
            + "#38,#39),.CIRCULAR_ARC.,.T.,.F.) B_SPLINE_CURVE_WITH_KNOTS((3,2,2,2,3),(\n"
            + "    0.,1.570796326795,3.14159265359,4.712388980385,6.28318530718),\n"
            + ".UNSPECIFIED.) CURVE() GEOMETRIC_REPRESENTATION_ITEM() \n"
            + "RATIONAL_B_SPLINE_CURVE((1.,0.707106781187,1.,0.707106781187,1.,\n"
            + "0.707106781187,1.,0.707106781187,1.)) REPRESENTATION_ITEM(\n"
            + "  '') );";
        InstanceRecord rec = parse(file(text)).get(30);
        ComplexRecord c = rec.asComplex();
        assertEquals(Arrays.asList("BOUNDED_CURVE", "B_SPLINE_CURVE", "B_SPLINE_CURVE_WITH_KNOTS", "CURVE",
            "GEOMETRIC_REPRESENTATION_ITEM", "RATIONAL_B_SPLINE_CURVE", "REPRESENTATION_ITEM"), c.typeNames());
        assertEquals("BOUNDED_CURVE+B_SPLINE_CURVE+B_SPLINE_CURVE_WITH_KNOTS+CURVE"
            + "+GEOMETRIC_REPRESENTATION_ITEM+RATIONAL_B_SPLINE_CURVE+REPRESENTATION_ITEM", c.key());
        assertTrue(c.hasType("RATIONAL_B_SPLINE_CURVE"));
        assertFalse(c.hasType("LINE"));

        SimpleRecord bspline = c.part("B_SPLINE_CURVE");
        assertEquals(30, bspline.getId());
        assertEquals(2, bspline.param(0).asInt());
        assertEquals(9, bspline.param(1).asList().size());
        assertEquals(38, bspline.param(1).asList().get(7).asReference());
        assertEquals("CIRCULAR_ARC", bspline.param(2).asEnum());

        List<Parameter> knots = c.part("B_SPLINE_CURVE_WITH_KNOTS").param(1).asList();
        assertEquals(5, knots.size());
        assertEquals(1.570796326795, knots.get(1).asDouble(), EPS);

        List<Parameter> weights = c.part("RATIONAL_B_SPLINE_CURVE").param(0).asList();
        assertEquals(9, weights.size());
        assertEquals(0.707106781187, weights.get(1).asDouble(), EPS);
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
