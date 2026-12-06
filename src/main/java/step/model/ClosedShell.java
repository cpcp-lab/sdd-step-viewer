package step.model;

import java.util.List;

/** {@code CLOSED_SHELL}: the closed boundary of a solid. */
public class ClosedShell extends ConnectedFaceSet {

    public ClosedShell(int id, String name, List<Face> cfsFaces) {
        super(id, name, cfsFaces);
    }

    @Override
    public String getStepType() {
        return "CLOSED_SHELL";
    }
}
