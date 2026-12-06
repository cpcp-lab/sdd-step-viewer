package step.p21;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A list parameter, such as {@code (#1,#2,#3)}. Lists may be nested. */
public final class ListParam extends Parameter {

    private final List<Parameter> elements;

    public ListParam(List<Parameter> elements) {
        this.elements = Collections.unmodifiableList(new ArrayList<Parameter>(elements));
    }

    @Override
    public String kind() {
        return "list";
    }

    @Override
    public List<Parameter> asList() {
        return elements;
    }

    /** Returns the number of elements. */
    public int size() {
        return elements.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < elements.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(elements.get(i));
        }
        return sb.append(')').toString();
    }
}
