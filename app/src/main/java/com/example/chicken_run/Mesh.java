package com.example.chicken_run;

import android.opengl.GLES20;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * One renderable object: its vertex geometry (positions + normals) plus a solid
 * Blinn-Phong material colour. Pure geometry — the camera/light/transform live
 * in GameRenderer, which binds them before calling draw().
 */
public class Mesh {
    private final FloatBuffer positionBuffer;
    private final FloatBuffer normalBuffer;
    private final int vertexCount;

    public final float[] color; // rgb material colour, 0..1

    public Mesh(float[] positions, float[] normals, float r, float g, float b) {
        this.vertexCount = positions.length / 3;
        this.positionBuffer = toBuffer(positions);
        this.normalBuffer = toBuffer(normals);
        this.color = new float[]{r, g, b};
    }

    /** Bind this mesh's buffers to the given attribute handles and draw it. */
    public void draw(int positionHandle, int normalHandle) {
        positionBuffer.position(0);
        GLES20.glEnableVertexAttribArray(positionHandle);
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, positionBuffer);

        normalBuffer.position(0);
        GLES20.glEnableVertexAttribArray(normalHandle);
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 0, normalBuffer);

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount);

        GLES20.glDisableVertexAttribArray(positionHandle);
        GLES20.glDisableVertexAttribArray(normalHandle);
    }

    private static FloatBuffer toBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }
}
