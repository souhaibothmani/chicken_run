package com.example.chicken_run;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Scrolling, horizontally-tiling background drawn as a 2D backdrop behind the
 * 3D scene. The image is NPOT, so GL_REPEAT can't tile it in GL ES 2.0; instead
 * we draw two full-screen copies side by side and slide them left, wrapping when
 * one fully leaves the screen — seamless because the farm art tiles horizontally.
 */
public class Background {

    private static final String VERTEX_SRC =
            "attribute vec2 aPosition;\n" +      // fullscreen quad in clip space [-1,1]
            "attribute vec2 aTexCoord;\n" +
            "uniform float uXOffset;\n" +        // horizontal slide, in clip-space units
            "varying vec2 vTexCoord;\n" +
            "void main() {\n" +
            "  gl_Position = vec4(aPosition.x + uXOffset, aPosition.y, 0.0, 1.0);\n" +
            "  vTexCoord = aTexCoord;\n" +
            "}\n";

    private static final String FRAGMENT_SRC =
            "precision mediump float;\n" +
            "varying vec2 vTexCoord;\n" +
            "uniform sampler2D uTexture;\n" +
            "void main() {\n" +
            "  gl_FragColor = texture2D(uTexture, vTexCoord);\n" +
            "}\n";

    private final int program;
    private final int aPosition, aTexCoord, uXOffset, uTexture;
    private final FloatBuffer positionBuffer, texCoordBuffer;
    private final int textureId;

    private float scroll = 0f;          // 0..2 ; one full screen width = 2 clip units

    public Background(Context context) {
        program = buildProgram();
        aPosition = GLES20.glGetAttribLocation(program, "aPosition");
        aTexCoord = GLES20.glGetAttribLocation(program, "aTexCoord");
        uXOffset = GLES20.glGetUniformLocation(program, "uXOffset");
        uTexture = GLES20.glGetUniformLocation(program, "uTexture");

        // fullscreen quad as a triangle strip; screen-top samples image-top (t=0)
        float[] positions = {
                -1f, -1f,   // bottom-left
                 1f, -1f,   // bottom-right
                -1f,  1f,   // top-left
                 1f,  1f,   // top-right
        };
        float[] texCoords = {
                0f, 1f,
                1f, 1f,
                0f, 0f,
                1f, 0f,
        };
        positionBuffer = toBuffer(positions);
        texCoordBuffer = toBuffer(texCoords);

        textureId = loadTexture(context, "background.jpg");
    }

    /** Draw the scrolling backdrop. {@code speed} is clip units/sec, set by the game's pace. */
    public void draw(float dt, float speed) {
        scroll += speed * dt;
        if (scroll >= 2f) scroll -= 2f;

        boolean depthWasOn = GLES20.glIsEnabled(GLES20.GL_DEPTH_TEST);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);

        GLES20.glUseProgram(program);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glUniform1i(uTexture, 0);

        positionBuffer.position(0);
        GLES20.glEnableVertexAttribArray(aPosition);
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, positionBuffer);
        texCoordBuffer.position(0);
        GLES20.glEnableVertexAttribArray(aTexCoord);
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer);

        // two copies: one sliding out to the left, one following behind on the right
        GLES20.glUniform1f(uXOffset, -scroll);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        GLES20.glUniform1f(uXOffset, -scroll + 2f);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glDisableVertexAttribArray(aPosition);
        GLES20.glDisableVertexAttribArray(aTexCoord);

        if (depthWasOn) GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }

    private static int loadTexture(Context context, String filename) {
        int[] ids = new int[1];
        GLES20.glGenTextures(1, ids, 0);
        int id = ids[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id);
        // NPOT-safe: CLAMP_TO_EDGE + LINEAR, no mipmaps
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        try {
            Bitmap bitmap = BitmapFactory.decodeStream(context.getAssets().open(filename));
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0);
            bitmap.recycle();
        } catch (IOException e) {
            e.printStackTrace(); // missing file -> empty texture; scene still renders
        }
        return id;
    }

    private static FloatBuffer toBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }

    private static int buildProgram() {
        int vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER);
        GLES20.glShaderSource(vs, VERTEX_SRC);
        GLES20.glCompileShader(vs);
        int fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER);
        GLES20.glShaderSource(fs, FRAGMENT_SRC);
        GLES20.glCompileShader(fs);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        return p;
    }
}
