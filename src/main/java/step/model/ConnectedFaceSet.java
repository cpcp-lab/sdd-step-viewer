package step.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** {@code CONNECTED_FACE_SET}: a set of faces connected by their edges. */
public abstract class ConnectedFaceSet extends TopologicalRepresentationItem {

    private final List<Face> cfsFaces;

    protected ConnectedFaceSet(int id, String name, List<Face> cfsFaces) {
        super(id, name);
        this.cfsFaces = Collections.unmodifiableList(new ArrayList<Face>(cfsFaces));
    }

    public List<Face> getCfsFaces() {
        return cfsFaces;
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        return new ArrayList<TopologicalRepresentationItem>(cfsFaces);
    }
}
