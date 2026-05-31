package com.example.chicken_run;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Renders the runner scene with Blinn-Phong lighting over the scrolling farm
 * background. The chicken runs in place on the left while eggs and bombs scroll
 * in from the right, spawned randomly with a difficulty ramp (max 3 bombs in a
 * row). Collision/scoring lands in the next milestone.
 */
public class GameRenderer implements GLSurfaceView.Renderer {

    /** One scrolling item travelling right-to-left past the chicken. */
    private static final class Item {
        float x;
        boolean bomb;
        Item(float x, boolean bomb) { this.x = x; this.bomb = bomb; }
    }

    private final Context context;

    private int program;
    // attribute handles
    private int aPosition, aNormal;
    // uniform handles
    private int uMVP, uModel, uNormalMatrix;
    private int uLightPos, uViewPos, uLightColor, uObjectColor;
    private int uAmbientStrength, uSpecularStrength, uShininess;

    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] model = new float[16];
    private final float[] mvp = new float[16];
    private final float[] normalMat = new float[9];

    private final float[] cameraPos = {0f, 1.5f, 8f};
    private final float[] lightPos = {3f, 4f, 5f};

    private Mesh chicken, egg, bomb;
    private Background background;

    // ── runner / game state ──
    private static final float CHICKEN_X = -3.0f;   // front of the horde runs in place here
    private static final float SPAWN_X = 9f;        // items appear off the right edge
    private static final float DESPAWN_X = -10f;    // recycled once past the left edge
    private static final float CHICKEN_SIZE = 1.2f; // OBJ is auto-fit to this size on load
    private static final float CHICKEN_HALF = 0.5f; // collision half-extent per chicken (< art = forgiving)
    private static final float ITEM_HALF = 0.5f;    // collision half-extent per egg/bomb
    private static final float HOP_AMP = 0.35f;     // running hop height
    private static final int MAX_VISIBLE_CHICKENS = 24; // crowd render cap (count can exceed this)

    // jump (tap to leap the whole fleet over an item). Tuned so the airborne window
    // (~0.89s above clearance) exceeds the item's worst-case crossing time at every speed.
    private static final float JUMP_VELOCITY = 10f;  // initial up-speed -> ~2.78 peak
    private static final float GRAVITY = 18f;
    private float jumpY = 0f;
    private float jumpVel = 0f;
    private boolean airborne = false;

    private final List<Item> items = new ArrayList<>();
    private final Random random = new Random();
    private int consecutiveBombs = 0;

    // ── horde ──
    private int horde = 1;
    /** Fixed cluster layout: per slot {dx, dz, hopPhaseOffset}. */
    private final float[][] crowdOffsets = new float[MAX_VISIBLE_CHICKENS][3];

    /** Menu backdrop → active run → frozen game-over. */
    private enum State { MENU, PLAYING, GAME_OVER }
    private volatile State state = State.MENU;

    /** Events pushed to the UI (on the GL thread; the Activity bounces them to main). */
    public interface GameListener {
        void onHordeChanged(int count);
        void onScoreChanged(int score);
        void onGameOver(int score);
    }
    private volatile GameListener listener;
    public void setListener(GameListener l) { this.listener = l; }

    private float distance = 0f;   // score = metres travelled this run
    private int lastScoreInt = 0;  // last reported floored score, to throttle HUD updates

    private float worldSpeed = 4f;   // units/sec the items scroll left; ramps over time
    private float spawnTimer = 0f;   // counts down to the next spawn
    private float elapsed = 0f;      // total seconds, drives the difficulty ramp
    private float runPhase = 0f;     // chicken hop animation phase
    private long lastFrameNs = 0L;   // for per-frame dt

    public GameRenderer(Context context) {
        this.context = context;
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        GLES20.glClearColor(0.45f, 0.62f, 0.80f, 1f); // sky-ish ambient background
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);

        program = buildProgram(
                readRaw(R.raw.blinn_vertex),
                readRaw(R.raw.blinn_fragment));

        aPosition = GLES20.glGetAttribLocation(program, "aPosition");
        aNormal = GLES20.glGetAttribLocation(program, "aNormal");
        uMVP = GLES20.glGetUniformLocation(program, "uMVP");
        uModel = GLES20.glGetUniformLocation(program, "uModel");
        uNormalMatrix = GLES20.glGetUniformLocation(program, "uNormalMatrix");
        uLightPos = GLES20.glGetUniformLocation(program, "uLightPos");
        uViewPos = GLES20.glGetUniformLocation(program, "uViewPos");
        uLightColor = GLES20.glGetUniformLocation(program, "uLightColor");
        uObjectColor = GLES20.glGetUniformLocation(program, "uObjectColor");
        uAmbientStrength = GLES20.glGetUniformLocation(program, "uAmbientStrength");
        uSpecularStrength = GLES20.glGetUniformLocation(program, "uSpecularStrength");
        uShininess = GLES20.glGetUniformLocation(program, "uShininess");

        ObjLoader chickenObj = new ObjLoader(context, "chicken.OBJ");
        // auto-fit: recenter to origin + scale to a known size, so any model is visible
        normalizeInPlace(chickenObj.positions, CHICKEN_SIZE);
        chicken = new Mesh(chickenObj.positions, chickenObj.normals, 0.95f, 0.82f, 0.25f);
        egg = MeshFactory.makeEgg();
        bomb = MeshFactory.makeBomb();

        background = new Background(context);

        // lay the crowd out: shallow in the run direction (so items can be jumped over),
        // wide toward/away from camera (so it still reads as a crowd)
        Random r = new Random(7);
        for (int i = 0; i < MAX_VISIBLE_CHICKENS; i++) {
            crowdOffsets[i][0] = -r.nextFloat() * 0.6f;          // dx: shallow depth
            crowdOffsets[i][1] = r.nextFloat() * 3.2f - 1.6f;    // dz: wide sideways
            crowdOffsets[i][2] = r.nextFloat() * 6.28f;          // hop phase offset
        }
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        float aspect = (float) width / height;
        Matrix.perspectiveM(projection, 0, 45f, aspect, 0.1f, 100f);
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        float dt = nextDeltaSeconds();
        update(dt);

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        // backdrop scrolls with the pace while playing; drifts on the menu; freezes on game over
        float bgSpeed = state == State.PLAYING ? worldSpeed * 0.08f
                      : state == State.MENU ? 0.3f : 0f;
        background.draw(dt, bgSpeed);

        Matrix.setLookAtM(view, 0,
                cameraPos[0], cameraPos[1], cameraPos[2],
                0f, 0.5f, 0f,
                0f, 1f, 0f);

        GLES20.glUseProgram(program);
        GLES20.glUniform3fv(uLightPos, 1, lightPos, 0);
        GLES20.glUniform3fv(uViewPos, 1, cameraPos, 0);
        GLES20.glUniform3f(uLightColor, 1f, 1f, 1f);
        GLES20.glUniform1f(uAmbientStrength, 0.25f);
        GLES20.glUniform1f(uSpecularStrength, 0.6f);
        GLES20.glUniform1f(uShininess, 32f);

        // the horde: a crowd of hopping chickens, sized by the current count
        int shown = Math.min(horde, MAX_VISIBLE_CHICKENS);
        for (int i = 0; i < shown; i++) {
            drawMesh(chicken, CHICKEN_X + crowdOffsets[i][0], chickenY(i), crowdOffsets[i][1], 1.0f);
        }

        // eggs and bombs scrolling in toward the horde
        for (Item item : items) {
            drawMesh(item.bomb ? bomb : egg, item.x, 0f, 0f, 1.0f);
        }
    }

    /** Recenter a position array to the origin and scale its largest dimension to targetSize. */
    private static void normalizeInPlace(float[] p, float targetSize) {
        if (p.length < 3) return;
        float minX = p[0], minY = p[1], minZ = p[2];
        float maxX = p[0], maxY = p[1], maxZ = p[2];
        for (int i = 0; i < p.length; i += 3) {
            minX = Math.min(minX, p[i]);     maxX = Math.max(maxX, p[i]);
            minY = Math.min(minY, p[i + 1]); maxY = Math.max(maxY, p[i + 1]);
            minZ = Math.min(minZ, p[i + 2]); maxZ = Math.max(maxZ, p[i + 2]);
        }
        float cx = (minX + maxX) * 0.5f, cy = (minY + maxY) * 0.5f, cz = (minZ + maxZ) * 0.5f;
        float dim = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ));
        if (dim <= 0f) dim = 1f;
        float s = targetSize / dim;
        for (int i = 0; i < p.length; i += 3) {
            p[i]     = (p[i]     - cx) * s;
            p[i + 1] = (p[i + 1] - cy) * s;
            p[i + 2] = (p[i + 2] - cz) * s;
        }
    }

    private void notifyHorde() {
        GameListener l = listener;
        if (l != null) l.onHordeChanged(horde);
    }

    private void notifyScore(int score) {
        GameListener l = listener;
        if (l != null) l.onScoreChanged(score);
    }

    /** Advance game state by dt seconds. Only PLAYING runs the simulation. */
    private void update(float dt) {
        if (state == State.MENU) { runPhase += dt * 8f; return; } // idle hop on the menu
        if (state != State.PLAYING) return;                       // GAME_OVER: frozen

        elapsed += dt;
        worldSpeed = Math.min(3.5f + elapsed * 0.18f, 13f); // keeps speeding up over time
        runPhase += dt * (5f + worldSpeed);                 // legs pump faster as it speeds up
        distance += worldSpeed * dt;
        int s = (int) distance;
        if (s != lastScoreInt) { lastScoreInt = s; notifyScore(s); }

        if (airborne) {                                     // simple ballistic jump
            jumpY += jumpVel * dt;
            jumpVel -= GRAVITY * dt;
            if (jumpY <= 0f) { jumpY = 0f; jumpVel = 0f; airborne = false; }
        }

        BVH fleet = buildFleetBVH();

        for (Iterator<Item> it = items.iterator(); it.hasNext(); ) {
            Item item = it.next();
            item.x -= worldSpeed * dt;
            // does this egg/bomb overlap any chicken right now? (jumped-over items miss in Y)
            AABB q = AABB.fromCenter(item.x, 0f, 0f, ITEM_HALF);
            if (fleet.firstOverlap(q) >= 0) {
                if (item.bomb) horde -= 1;     // bomb: lose a chicken
                else horde += 1;               // egg: gain a chicken
                it.remove();
                notifyHorde();
                if (horde <= 0) { gameOver(); return; }
            } else if (item.x < DESPAWN_X) {
                it.remove();                   // dodged item leaving the field
            }
        }

        spawnTimer -= dt;
        if (spawnTimer <= 0f) {
            spawn();
            float interval = Math.max(1.9f - elapsed * 0.02f, 1.1f); // sparser, tightening slowly
            spawnTimer = interval;
        }
    }

    /** Begin a fresh run. Called from the UI via queueEvent (so it lands on the GL thread). */
    public void startGame() {
        state = State.PLAYING;
        horde = 1;
        items.clear();
        elapsed = 0f;
        distance = 0f;
        lastScoreInt = 0;
        worldSpeed = 3.5f;
        spawnTimer = 0f;
        jumpY = 0f; jumpVel = 0f; airborne = false;
        notifyHorde();
        notifyScore(0);
    }

    /** Return to the menu backdrop (idle chicken, drifting scenery). */
    public void toMenu() {
        state = State.MENU;
        horde = 1;
        items.clear();
        jumpY = 0f; jumpVel = 0f; airborne = false;
    }

    private void gameOver() {
        state = State.GAME_OVER;
        items.clear();
        GameListener l = listener;
        if (l != null) l.onGameOver((int) distance);
    }

    /** Build a fresh BVH over the visible chickens' current world AABBs (they hop/jump). */
    private BVH buildFleetBVH() {
        int shown = Math.min(horde, MAX_VISIBLE_CHICKENS);
        List<AABB> boxes = new ArrayList<>(shown);
        for (int i = 0; i < shown; i++) {
            boxes.add(AABB.fromCenter(
                    CHICKEN_X + crowdOffsets[i][0], chickenY(i), crowdOffsets[i][1], CHICKEN_HALF));
        }
        return new BVH(boxes);
    }

    /** Current world Y of chicken i: the shared jump plus its own running hop. */
    private float chickenY(int i) {
        return jumpY + Math.abs((float) Math.sin(runPhase + crowdOffsets[i][2])) * HOP_AMP;
    }

    /** Tap handler: launch the whole fleet if it's playing and on the ground. GL thread. */
    public void jump() {
        if (state == State.PLAYING && !airborne) { jumpVel = JUMP_VELOCITY; airborne = true; }
    }

    /** Spawn one item off the right edge: random egg/bomb, but never 4+ bombs in a row. */
    private void spawn() {
        boolean bomb = consecutiveBombs < 3 && random.nextFloat() < 0.4f;
        consecutiveBombs = bomb ? consecutiveBombs + 1 : 0;
        items.add(new Item(SPAWN_X, bomb));
    }

    /** Seconds since the previous frame, clamped to avoid jumps after a pause. */
    private float nextDeltaSeconds() {
        long now = System.nanoTime();
        if (lastFrameNs == 0L) { lastFrameNs = now; return 0f; }
        float dt = (now - lastFrameNs) / 1_000_000_000f;
        lastFrameNs = now;
        return Math.min(dt, 0.05f);
    }

    private void drawMesh(Mesh mesh, float x, float y, float z, float scale) {
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, x, y, z);
        Matrix.scaleM(model, 0, scale, scale, scale);

        Matrix.multiplyMM(mvp, 0, view, 0, model, 0);
        Matrix.multiplyMM(mvp, 0, projection, 0, mvp, 0);

        computeNormalMatrix(model, normalMat);

        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
        GLES20.glUniformMatrix3fv(uNormalMatrix, 1, false, normalMat, 0);
        GLES20.glUniform3fv(uObjectColor, 1, mesh.color, 0);

        mesh.draw(aPosition, aNormal);
    }

    /** Normal matrix = inverse-transpose of the model's upper-left 3x3. */
    private static void computeNormalMatrix(float[] model4, float[] out3) {
        float[] inv = new float[16];
        float[] invT = new float[16];
        Matrix.invertM(inv, 0, model4, 0);
        Matrix.transposeM(invT, 0, inv, 0);
        out3[0] = invT[0]; out3[1] = invT[1]; out3[2] = invT[2];
        out3[3] = invT[4]; out3[4] = invT[5]; out3[5] = invT[6];
        out3[6] = invT[8]; out3[7] = invT[9]; out3[8] = invT[10];
    }

    private String readRaw(int resId) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(context.getResources().openRawResource(resId)))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception e) {
            e.printStackTrace();
        }
        return sb.toString();
    }

    private static int buildProgram(String vertexSrc, String fragmentSrc) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, vertexSrc);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        return p;
    }

    private static int compile(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        return shader;
    }
}
