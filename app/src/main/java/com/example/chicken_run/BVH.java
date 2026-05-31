package com.example.chicken_run;

import java.util.List;

/**
 * Bounding Volume Hierarchy over the fleet of chickens. Each leaf wraps one
 * chicken's AABB; internal nodes hold the union of their children. A query AABB
 * (an incoming egg/bomb) is tested top-down, skipping whole subtrees whose
 * union box it can't reach — so collision stays cheap as the fleet grows,
 * instead of testing the item against every chicken.
 *
 * Built fresh each frame because the chickens move (hopping / jumping). The tree
 * is a median split on the widest axis of the set's centroids.
 */
public class BVH {

    private static final class Node {
        AABB box;
        Node left, right;
        int leafObject = -1; // >=0 only for leaves: index into the input list
    }

    private final Node root;

    public BVH(List<AABB> objects) {
        Integer[] idx = new Integer[objects.size()];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        root = objects.isEmpty() ? null : build(objects, idx, 0, idx.length);
    }

    private Node build(List<AABB> objects, Integer[] idx, int start, int end) {
        Node node = new Node();
        node.box = objects.get(idx[start]);
        for (int i = start + 1; i < end; i++) node.box = AABB.union(node.box, objects.get(idx[i]));

        int count = end - start;
        if (count == 1) {
            node.leafObject = idx[start];
            return node;
        }

        int axis = widestAxis(node.box);
        // simple sort of this slice by centroid along the chosen axis (insertion sort, tiny slices)
        for (int i = start + 1; i < end; i++) {
            Integer key = idx[i];
            float keyC = centroid(objects.get(key), axis);
            int j = i - 1;
            while (j >= start && centroid(objects.get(idx[j]), axis) > keyC) {
                idx[j + 1] = idx[j];
                j--;
            }
            idx[j + 1] = key;
        }

        int mid = start + count / 2;
        node.left = build(objects, idx, start, mid);
        node.right = build(objects, idx, mid, end);
        return node;
    }

    /** Index of a chicken whose box overlaps the query, or -1 if none. */
    public int firstOverlap(AABB query) {
        return root == null ? -1 : firstOverlap(root, query);
    }

    private int firstOverlap(Node node, AABB query) {
        if (!node.box.overlaps(query)) return -1;       // prune whole subtree
        if (node.leafObject >= 0) return node.leafObject; // leaf box really overlaps
        int hit = firstOverlap(node.left, query);
        return hit >= 0 ? hit : firstOverlap(node.right, query);
    }

    private static int widestAxis(AABB b) {
        float dx = b.maxX - b.minX, dy = b.maxY - b.minY, dz = b.maxZ - b.minZ;
        if (dx >= dy && dx >= dz) return 0;
        return dy >= dz ? 1 : 2;
    }

    private static float centroid(AABB b, int axis) {
        return axis == 0 ? b.centerX() : axis == 1 ? b.centerY() : b.centerZ();
    }
}
