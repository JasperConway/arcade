package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Tap to lift a paper plane through gaps between towers. */
final class GlideGame extends GameView {
    private static final class Tower {
        float x, gapY;
        boolean passed;
        int seed;
    }

    private final List<Tower> towers = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint sky = new Paint();
    private float y, vy, t, ground, scroll;
    private boolean started;
    private final float[] starX = new float[28], starY = new float[28];

    GlideGame(Context c) { super(c, "glide", false); }

    private float px() { return getWidth() * 0.28f; }
    private float gap() { return 138 * dp; }
    private float towerW() { return 54 * dp; }

    @Override protected void reset() {
        sky.setShader(new LinearGradient(0, 0, 0, getHeight(), 0xFF2A1C5C, 0xFFE58A63, Shader.TileMode.CLAMP));
        ground = getHeight() - 44 * dp;
        y = getHeight() * 0.42f;
        vy = 0;
        towers.clear();
        started = false;
        Random sr = new Random(7);
        for (int i = 0; i < starX.length; i++) { starX[i] = sr.nextFloat(); starY[i] = sr.nextFloat() * sr.nextFloat(); }
        for (int i = 0; i < 3; i++) addTower(getWidth() + 80 * dp + i * 190 * dp);
    }

    private void addTower(float x) {
        Tower tw = new Tower();
        tw.x = x;
        float minY = 90 * dp + gap() / 2, maxY = ground - 40 * dp - gap() / 2;
        tw.gapY = minY + rnd.nextFloat() * (maxY - minY);
        tw.seed = rnd.nextInt(1000);
        towers.add(tw);
    }

    @Override protected void step(float dt, boolean over) {
        t += dt;
        if (over) {
            if (y < ground - 10 * dp) { vy += 1400 * dp * dt; y = Math.min(ground - 10 * dp, y + vy * dt); }
            return;
        }
        if (!started) {
            y = getHeight() * 0.42f + (float) Math.sin(t * 3) * 8 * dp;
            return;
        }
        float speed = (135 + Math.min(60, score * 2)) * dp;
        scroll += speed * dt;
        vy += 1300 * dp * dt;
        y += vy * dt;
        for (Tower tw : towers) {
            tw.x -= speed * dt;
            if (!tw.passed && tw.x + towerW() < px()) {
                tw.passed = true;
                score++;
            }
        }
        if (towers.get(0).x < -towerW()) {
            towers.remove(0);
            addTower(towers.get(towers.size() - 1).x + 190 * dp);
        }
        float r = 11 * dp;
        if (y + r > ground || y - r < 0) { gameOver(false); return; }
        for (Tower tw : towers) {
            if (px() + r > tw.x && px() - r < tw.x + towerW()
                    && (y - r < tw.gapY - gap() / 2 || y + r > tw.gapY + gap() / 2)) {
                gameOver(false);
                return;
            }
        }
    }

    @Override protected boolean touch(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            started = true;
            vy = -390 * dp;
        }
        return true;
    }

    @Override protected void render(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, sky);
        fill.setColor(0x99FFFFFF);
        for (int i = 0; i < starX.length; i++) {
            float sx = ((starX[i] * w - scroll * 0.05f) % w + w) % w, sy = starY[i] * h * 0.6f;
            c.drawCircle(sx, sy, (i % 3 == 0 ? 1.6f : 1f) * dp, fill);
        }
        // far skyline
        fill.setColor(0xFF4A2E6E);
        for (int i = 0; i < 12; i++) {
            float bw = 46 * dp, bx = ((i * bw - scroll * 0.3f) % (bw * 12) + bw * 12) % (bw * 12) - bw;
            float bh = (50 + (i * 37) % 70) * dp;
            c.drawRect(bx, ground - bh, bx + bw - 4 * dp, ground, fill);
        }

        for (Tower tw : towers) {
            drawTower(c, tw.x, 0, tw.gapY - gap() / 2, tw.seed, true);
            drawTower(c, tw.x, tw.gapY + gap() / 2, ground, tw.seed + 7, false);
        }

        fill.setColor(0xFF22173D);
        c.drawRect(0, ground, w, h, fill);
        fill.setColor(0xFF3A2A66);
        for (int i = 0; i < 12; i++) {
            float x = ((i * 40 * dp - scroll) % (40 * dp * 12) + 40 * dp * 12) % (40 * dp * 12) - 40 * dp;
            c.drawRect(x, ground + 8 * dp, x + 22 * dp, ground + 12 * dp, fill);
        }

        c.save();
        float angle = Math.max(-28, Math.min(60, vy / (9 * dp)));
        c.rotate(started ? angle : 0, px(), y);
        MenuActivity.IconView.plane(c, px(), y, 13 * dp, fill);
        c.restore();

        hud(c, 0xFFFFFFFF, 0xFFD8C8F5);
        if (!started && !over) {
            text.setTextSize(16 * dp);
            text.setColor(0xFFFFFFFF);
            c.drawText("Tap to fly", w / 2, h * 0.62f, text);
        }
    }

    private void drawTower(Canvas c, float x, float top, float bottom, int seed, boolean hanging) {
        float tw = towerW();
        if (bottom - top < 2) return;
        fill.setColor(0xFF2E1F57);
        c.drawRect(x, top, x + tw, bottom, fill);
        fill.setColor(0xFF3E2C72);
        c.drawRect(x, top, x + 6 * dp, bottom, fill);
        float capY = hanging ? bottom - 12 * dp : top;
        roundRect(c, x - 4 * dp, capY, x + tw + 4 * dp, capY + 12 * dp, 3 * dp, 0xFF54409A);
        // windows, some lit
        for (float wy = (hanging ? bottom - 26 * dp : top + 20 * dp); hanging ? wy > top : wy < bottom - 6 * dp; wy += hanging ? -14 * dp : 14 * dp) {
            for (int col = 0; col < 3; col++) {
                int s = (int) (seed * 31 + wy / dp * 7 + col * 13);
                fill.setColor((s % 5) < 2 ? 0xFFFFD27A : 0xFF443276);
                float wx = x + 12 * dp + col * 13 * dp;
                c.drawRect(wx, wy, wx + 7 * dp, wy + 7 * dp, fill);
            }
        }
    }
}
