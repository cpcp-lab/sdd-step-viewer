package step.p21;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class ParameterTest {

    private static final double EPS = 1e-12;

    @Test
    public void numbers() {
        NumberParam i = NumberParam.ofInteger(2);
        assertTrue(i.isInteger());
        assertEquals(2, i.asInt());
        assertEquals(2.0, i.asDouble(), EPS); // an integer can be read as a real

        NumberParam r = NumberParam.ofReal(7.0);
        assertFalse(r.isInteger());
        assertEquals(7.0, r.asDouble(), EPS);
        assertThrows(r, "asInt"); // a real cannot be read as an integer
    }

    @Test
    public void string() {
        Parameter p = new StringParam("abc");
        assertEquals("abc", p.asString());
        assertThrows(p, "asDouble");
        assertThrows(p, "asReference");
    }

    @Test
    public void enumerationsAndBooleans() {
        assertTrue(new EnumParam("T").asBoolean());
        assertFalse(new EnumParam("F").asBoolean());
        Parameter u = new EnumParam("UNSPECIFIED");
        assertEquals("UNSPECIFIED", u.asEnum());
        assertThrows(u, "asBoolean");
        assertThrows(u, "asString");
    }

    @Test
    public void reference() {
        Parameter p = new ReferenceParam(188);
        assertEquals(188, p.asReference());
        assertThrows(p, "asInt");
    }

    @Test
    public void nestedList() {
        Parameter inner = new ListParam(Arrays.<Parameter>asList(NumberParam.ofReal(1.0), NumberParam.ofReal(2.0)));
        Parameter outer = new ListParam(Arrays.<Parameter>asList(inner, new ReferenceParam(3)));
        List<Parameter> elements = outer.asList();
        assertEquals(2, elements.size());
        assertEquals(2.0, elements.get(0).asList().get(1).asDouble(), EPS);
        assertEquals(3, elements.get(1).asReference());
        assertThrows(outer, "asDouble");
        try {
            elements.add(UnsetParam.INSTANCE);
            fail("the list must not be modifiable");
        } catch (UnsupportedOperationException expected) {
            // ok
        }
    }

    @Test
    public void unsetAndDerived() {
        assertTrue(UnsetParam.INSTANCE.isUnset());
        assertFalse(UnsetParam.INSTANCE.isDerived());
        assertTrue(DerivedParam.INSTANCE.isDerived());
        assertFalse(DerivedParam.INSTANCE.isUnset());
        assertFalse(new StringParam("").isUnset());
        assertThrows(UnsetParam.INSTANCE, "asDouble");
        assertThrows(DerivedParam.INSTANCE, "asReference");
    }

    @Test
    public void typedValueDelegates() {
        TypedParam p = new TypedParam("LENGTH_MEASURE", NumberParam.ofReal(1.0E-7));
        assertEquals("LENGTH_MEASURE", p.getTypeName());
        assertEquals(1.0E-7, p.asDouble(), 1e-20);
        assertThrows(p, "asString");
    }

    @Test
    public void mismatchMessage() {
        try {
            new StringParam("abc").asDouble();
            fail();
        } catch (Part21Exception e) {
            assertEquals("expected number but was string 'abc'", e.getMessage());
        }
    }

    /** Calls the accessor {@code method} and checks that it throws Part21Exception. */
    private static void assertThrows(Parameter p, String method) {
        try {
            if (method.equals("asDouble")) {
                p.asDouble();
            } else if (method.equals("asInt")) {
                p.asInt();
            } else if (method.equals("asString")) {
                p.asString();
            } else if (method.equals("asBoolean")) {
                p.asBoolean();
            } else if (method.equals("asReference")) {
                p.asReference();
            } else {
                throw new IllegalArgumentException(method);
            }
            fail(method + " on " + p.kind() + " must throw");
        } catch (Part21Exception expected) {
            // ok
        }
    }
}
