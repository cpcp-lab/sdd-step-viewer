package step.model;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code TOPOLOGICAL_REPRESENTATION_ITEM}: vertices, edges, loops, faces, and shells.
 *
 * <p>The topology forms a <b>Composite</b>: each item returns its parts with
 * {@link #children()}, so a tree walk needs no knowledge of the concrete types.</p>
 */
public abstract class TopologicalRepresentationItem extends RepresentationItem {

    protected TopologicalRepresentationItem(int id, String name) {
        super(id, name);
    }

    /** Returns the direct parts of this item, e.g. the faces of a shell. Leaves return an empty list. */
    public abstract List<TopologicalRepresentationItem> children();

    /**
     * Returns the distinct items of type {@code type} in the tree below this item, including
     * this item itself, in the order in which they are first reached. An item that is shared,
     * like an edge used by two faces, is returned once.
     */
    public <T extends TopologicalRepresentationItem> List<T> collect(Class<T> type) {
        List<T> result = new ArrayList<T>();
        collect(this, type, new IdentityHashMap<TopologicalRepresentationItem, Boolean>(), result);
        return result;
    }

    private static <T extends TopologicalRepresentationItem> void collect(TopologicalRepresentationItem item,
            Class<T> type, Map<TopologicalRepresentationItem, Boolean> seen, List<T> result) {
        if (seen.containsKey(item)) {
            return;
        }
        seen.put(item, Boolean.TRUE);
        if (type.isInstance(item)) {
            result.add(type.cast(item));
        }
        for (TopologicalRepresentationItem child : item.children()) {
            collect(child, type, seen, result);
        }
    }
}
