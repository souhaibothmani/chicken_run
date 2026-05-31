package com.example.chicken_run;

/** Axis-aligned bounding box used by the BVH for fleet-vs-item collision. */
public class AABB {
    public float minX, minY, minZ;
    public float maxX, maxY, maxZ;

    public AABB(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        this.minX = minX; this.minY = minY; this.minZ = minZ;
        this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
    }

    /** Box centred at (cx,cy,cz) with the given half-extent on every axis. */
    public static AABB fromCenter(float cx, float cy, float cz, float half) {
        return new AABB(cx - half, cy - half, cz - half, cx + half, cy + half, cz + half);
    }

    /** Smallest box enclosing both a and b. */
    public static AABB union(AABB a, AABB b) {
        return new AABB(
                Math.min(a.minX, b.minX), Math.min(a.minY, b.minY), Math.min(a.minZ, b.minZ),
                Math.max(a.maxX, b.maxX), Math.max(a.maxY, b.maxY), Math.max(a.maxZ, b.maxZ));
    }

    /** True if this box and o overlap (touching counts) on all three axes. */
    public boolean overlaps(AABB o) {
        return minX <= o.maxX && maxX >= o.minX
                && minY <= o.maxY && maxY >= o.minY
                && minZ <= o.maxZ && maxZ >= o.minZ;
    }

    public float centerX() { return (minX + maxX) * 0.5f; }
    public float centerY() { return (minY + maxY) * 0.5f; }
    public float centerZ() { return (minZ + maxZ) * 0.5f; }
}
