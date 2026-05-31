package com.example.chicken_run;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural geometry for the two simple objects (egg, bomb) so we don't need
 * external models for them. Everything is built as triangles with exact
 * analytic normals, so Blinn-Phong lights them smoothly.
 */
public final class MeshFactory {

    private MeshFactory() {}

    /** Egg = ellipsoid, slightly taller than wide. Off-white. */
    public static Mesh makeEgg() {
        float[][] pn = ellipsoid(0.7f, 1.0f, 0.7f, 24, 16);
        return new Mesh(pn[0], pn[1], 0.96f, 0.93f, 0.84f);
    }

    /** Bomb = dark sphere with a short cylindrical fuse on top. */
    public static Mesh makeBomb() {
        List<Float> pos = new ArrayList<>();
        List<Float> nrm = new ArrayList<>();

        float[][] body = ellipsoid(0.8f, 0.8f, 0.8f, 24, 16);
        append(pos, nrm, body[0], body[1]);

        // fuse: thin cylinder rising from the top of the sphere
        float[][] fuse = cylinder(0.12f, 0.45f, 0.78f, 12);
        append(pos, nrm, fuse[0], fuse[1]);

        return new Mesh(toArray(pos), toArray(nrm), 0.15f, 0.15f, 0.18f);
    }

    // ── primitives ────────────────────────────────────────────────────────────

    /** UV ellipsoid centred at origin. Returns {positions, normals} as triangles. */
    private static float[][] ellipsoid(float rx, float ry, float rz, int sectors, int stacks) {
        List<Float> pos = new ArrayList<>();
        List<Float> nrm = new ArrayList<>();
        for (int i = 0; i < stacks; i++) {
            float phi0 = (float) (Math.PI * i / stacks - Math.PI / 2);
            float phi1 = (float) (Math.PI * (i + 1) / stacks - Math.PI / 2);
            for (int j = 0; j < sectors; j++) {
                float th0 = (float) (2 * Math.PI * j / sectors);
                float th1 = (float) (2 * Math.PI * (j + 1) / sectors);
                float[] a = ellipsoidVertex(rx, ry, rz, phi0, th0);
                float[] b = ellipsoidVertex(rx, ry, rz, phi1, th0);
                float[] c = ellipsoidVertex(rx, ry, rz, phi1, th1);
                float[] d = ellipsoidVertex(rx, ry, rz, phi0, th1);
                quad(pos, nrm, a, b, c, d);
            }
        }
        return new float[][]{toArray(pos), toArray(nrm)};
    }

    /** Position+normal for one ellipsoid vertex. Index 0..2 = pos, 3..5 = normal. */
    private static float[] ellipsoidVertex(float rx, float ry, float rz, float phi, float theta) {
        float cp = (float) Math.cos(phi), sp = (float) Math.sin(phi);
        float ct = (float) Math.cos(theta), st = (float) Math.sin(theta);
        float x = rx * cp * ct, y = ry * sp, z = rz * cp * st;
        // exact ellipsoid normal = (x/rx^2, y/ry^2, z/rz^2) normalised
        float nx = x / (rx * rx), ny = y / (ry * ry), nz = z / (rz * rz);
        float len = (float) Math.sqrt(nx*nx + ny*ny + nz*nz);
        if (len > 0) { nx /= len; ny /= len; nz /= len; }
        return new float[]{x, y, z, nx, ny, nz};
    }

    /** Vertical open cylinder, base at yBase, given radius and height. Side walls only. */
    private static float[][] cylinder(float radius, float height, float yBase, int sectors) {
        List<Float> pos = new ArrayList<>();
        List<Float> nrm = new ArrayList<>();
        for (int j = 0; j < sectors; j++) {
            float th0 = (float) (2 * Math.PI * j / sectors);
            float th1 = (float) (2 * Math.PI * (j + 1) / sectors);
            float[] a = cylinderVertex(radius, yBase, th0);
            float[] b = cylinderVertex(radius, yBase + height, th0);
            float[] c = cylinderVertex(radius, yBase + height, th1);
            float[] d = cylinderVertex(radius, yBase, th1);
            quad(pos, nrm, a, b, c, d);
        }
        return new float[][]{toArray(pos), toArray(nrm)};
    }

    private static float[] cylinderVertex(float radius, float y, float theta) {
        float ct = (float) Math.cos(theta), st = (float) Math.sin(theta);
        return new float[]{radius * ct, y, radius * st, ct, 0f, st};
    }

    // ── helpers ─────────────────────────────────────────────────────────────────

    /** Two triangles for a quad a-b-c-d, copying each vertex's pos+normal. */
    private static void quad(List<Float> pos, List<Float> nrm,
                             float[] a, float[] b, float[] c, float[] d) {
        vertex(pos, nrm, a); vertex(pos, nrm, b); vertex(pos, nrm, c);
        vertex(pos, nrm, a); vertex(pos, nrm, c); vertex(pos, nrm, d);
    }

    private static void vertex(List<Float> pos, List<Float> nrm, float[] v) {
        pos.add(v[0]); pos.add(v[1]); pos.add(v[2]);
        nrm.add(v[3]); nrm.add(v[4]); nrm.add(v[5]);
    }

    private static void append(List<Float> pos, List<Float> nrm, float[] p, float[] n) {
        for (float v : p) pos.add(v);
        for (float v : n) nrm.add(v);
    }

    private static float[] toArray(List<Float> list) {
        float[] a = new float[list.size()];
        for (int i = 0; i < a.length; i++) a[i] = list.get(i);
        return a;
    }
}
