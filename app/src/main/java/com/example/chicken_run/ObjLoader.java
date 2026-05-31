package com.example.chicken_run;

import android.content.Context;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads a Wavefront .OBJ from assets into flat position + normal arrays ready
 * for OpenGL. We only need geometry for Blinn-Phong (no UVs), so vt/vn tokens
 * in face lines are tolerated but ignored, and faces are triangulated by fan so
 * quads/n-gons load fine. If the file ships no vertex normals, we compute flat
 * per-face normals from the geometry.
 */
public class ObjLoader {
    public float[] positions;  // x,y,z per vertex, 3 floats
    public float[] normals;    // nx,ny,nz per vertex, 3 floats

    public ObjLoader(Context context, String filename) {
        List<float[]> vList = new ArrayList<>();   // "v x y z"
        List<float[]> vnList = new ArrayList<>();  // "vn x y z"

        List<Float> outPos = new ArrayList<>();
        List<Float> outNorm = new ArrayList<>();
        boolean haveFileNormals = false;

        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(context.getAssets().open(filename)));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("v ")) {
                    String[] p = line.trim().split("\\s+");
                    vList.add(new float[]{
                            Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});

                } else if (line.startsWith("vn ")) {
                    String[] p = line.trim().split("\\s+");
                    vnList.add(new float[]{
                            Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});

                } else if (line.startsWith("f ")) {
                    String[] p = line.trim().split("\\s+");
                    // triangulate the polygon as a fan: (1,2,3), (1,3,4), ...
                    for (int i = 2; i < p.length - 1; i++) {
                        haveFileNormals |= appendVertex(p[1], vList, vnList, outPos, outNorm);
                        haveFileNormals |= appendVertex(p[i], vList, vnList, outPos, outNorm);
                        haveFileNormals |= appendVertex(p[i + 1], vList, vnList, outPos, outNorm);
                    }
                }
            }
            reader.close();
        } catch (IOException e) {
            e.printStackTrace();
        }

        positions = toArray(outPos);
        normals = toArray(outNorm);
        if (!haveFileNormals) computeFlatNormals();
    }

    /** Resolve one face token "v", "v/vt", "v//vn" or "v/vt/vn". Returns true if a normal was read. */
    private static boolean appendVertex(String token, List<float[]> vList, List<float[]> vnList,
                                        List<Float> outPos, List<Float> outNorm) {
        String[] idx = token.split("/");
        int vi = parseIndex(idx[0], vList.size());
        float[] pos = vList.get(vi);
        outPos.add(pos[0]); outPos.add(pos[1]); outPos.add(pos[2]);

        boolean gotNormal = false;
        if (idx.length == 3 && !idx[2].isEmpty()) {
            int ni = parseIndex(idx[2], vnList.size());
            float[] n = vnList.get(ni);
            outNorm.add(n[0]); outNorm.add(n[1]); outNorm.add(n[2]);
            gotNormal = true;
        } else {
            outNorm.add(0f); outNorm.add(0f); outNorm.add(0f); // placeholder, filled later if needed
        }
        return gotNormal;
    }

    /** OBJ indices are 1-based; negative indices count from the end. */
    private static int parseIndex(String s, int count) {
        int i = Integer.parseInt(s);
        return i > 0 ? i - 1 : count + i;
    }

    /** Flat shading: one face normal (cross product) shared by its 3 vertices. */
    private void computeFlatNormals() {
        for (int i = 0; i + 8 < positions.length; i += 9) {
            float ex1 = positions[i+3]-positions[i],   ey1 = positions[i+4]-positions[i+1], ez1 = positions[i+5]-positions[i+2];
            float ex2 = positions[i+6]-positions[i],   ey2 = positions[i+7]-positions[i+1], ez2 = positions[i+8]-positions[i+2];
            float nx = ey1*ez2 - ez1*ey2;
            float ny = ez1*ex2 - ex1*ez2;
            float nz = ex1*ey2 - ey1*ex2;
            float len = (float) Math.sqrt(nx*nx + ny*ny + nz*nz);
            if (len > 0) { nx /= len; ny /= len; nz /= len; }
            for (int k = 0; k < 9; k += 3) {
                normals[i+k] = nx; normals[i+k+1] = ny; normals[i+k+2] = nz;
            }
        }
    }

    private static float[] toArray(List<Float> list) {
        float[] a = new float[list.size()];
        for (int i = 0; i < a.length; i++) a[i] = list.get(i);
        return a;
    }
}
