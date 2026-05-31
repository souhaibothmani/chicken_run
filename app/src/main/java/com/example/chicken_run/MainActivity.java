package com.example.chicken_run;

import android.app.Activity;
import android.graphics.Color;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private GLSurfaceView glView;
    private GameRenderer renderer;
    private ScoreStore scores;

    private TextView hudView;        // in-game count + score
    private LinearLayout menuPanel;  // start screen
    private LinearLayout overPanel;  // game-over screen
    private TextView menuBest;
    private TextView overScore;
    private TextView overBest;

    private int hudCount = 1;
    private int hudScore = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        scores = new ScoreStore(this);
        renderer = new GameRenderer(this);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        glView.setOnTouchListener((View v, MotionEvent e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                glView.queueEvent(renderer::jump);
                return true;
            }
            return false;
        });

        FrameLayout root = new FrameLayout(this);
        root.addView(glView);
        root.addView(buildHud());
        root.addView(buildMenuPanel());
        root.addView(buildOverPanel());
        setContentView(root);

        renderer.setListener(new GameRenderer.GameListener() {
            @Override public void onHordeChanged(int count) {
                runOnUiThread(() -> { hudCount = count; refreshHud(); });
            }
            @Override public void onScoreChanged(int score) {
                runOnUiThread(() -> { hudScore = score; refreshHud(); });
            }
            @Override public void onGameOver(int score) {
                runOnUiThread(() -> showGameOver(score));
            }
        });

        showMenu();
    }

    // ── screen transitions ──

    private void showMenu() {
        menuBest.setText("Best: " + scores.best());
        menuPanel.setVisibility(View.VISIBLE);
        overPanel.setVisibility(View.GONE);
        hudView.setVisibility(View.GONE);
        glView.queueEvent(renderer::toMenu);
    }

    private void startPlaying() {
        hudCount = 1; hudScore = 0; refreshHud();
        menuPanel.setVisibility(View.GONE);
        overPanel.setVisibility(View.GONE);
        hudView.setVisibility(View.VISIBLE);
        glView.queueEvent(renderer::startGame);
    }

    private void showGameOver(int score) {
        scores.addRun(score);
        overScore.setText("Score: " + score);
        overBest.setText("Best: " + scores.best());
        hudView.setVisibility(View.GONE);
        menuPanel.setVisibility(View.GONE);
        overPanel.setVisibility(View.VISIBLE);
    }

    private void refreshHud() {
        hudView.setText("🐔 " + hudCount + "     ⭐ " + hudScore);
    }

    // ── view building ──

    private TextView buildHud() {
        hudView = new TextView(this);
        hudView.setTextColor(Color.WHITE);
        hudView.setTextSize(26f);
        hudView.setShadowLayer(6f, 2f, 2f, Color.BLACK);
        hudView.setPadding(40, 32, 40, 32);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        hudView.setLayoutParams(lp);
        return hudView;
    }

    private LinearLayout buildMenuPanel() {
        menuPanel = panel();
        menuPanel.addView(title("CHICKEN RUN"));
        menuBest = label("Best: 0");
        menuPanel.addView(menuBest);
        menuPanel.addView(button("PLAY", v -> startPlaying()));
        return menuPanel;
    }

    private LinearLayout buildOverPanel() {
        overPanel = panel();
        overPanel.addView(title("GAME OVER"));
        overScore = label("Score: 0");
        overBest = label("Best: 0");
        overPanel.addView(overScore);
        overPanel.addView(overBest);
        overPanel.addView(button("PLAY AGAIN", v -> startPlaying()));
        overPanel.addView(button("MENU", v -> showMenu()));
        overPanel.setVisibility(View.GONE);
        return overPanel;
    }

    /** A full-screen, tap-absorbing, dimmed, centred column. */
    private LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setBackgroundColor(Color.argb(170, 0, 0, 0));
        p.setClickable(true);
        p.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return p;
    }

    private TextView title(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(44f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, 48);
        return t;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.WHITE);
        t.setTextSize(24f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 8, 0, 8);
        return t;
    }

    private Button button(String text, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(22f);
        b.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 24;
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onResume() {
        super.onResume();
        glView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        glView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        scores.close();
    }
}
