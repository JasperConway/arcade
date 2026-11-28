package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Swipe to steer; eat to grow; don't hit the walls or yourself. */
final class SnakeGame extends GameView {
    private static final int COLS = 15;
    private final List<int[]> body = new ArrayList<>();   // head first: {col, row}
    private final ArrayDeque<int[]> turns = new ArrayDeque<>();
    private final Random rnd = new Random();
    private int[] dir = {1, 0}, food;
    private int rows, grow;
    private float cell, left, top, acc, sx, sy, eatFlash;
    private boolean started;

    SnakeGame(Context c) { super(c, "snake", false); }

    @Override protected void reset() {
        cell = (getWidth() - 12 * dp) / COLS;
        float hudH = 76 * dp;
        rows = (int) ((getHeight() - hudH - 12 * dp) / cell);
        left = (getWidth() - cell * COLS) / 2;
        top = hudH + (getHeight() - hudH - rows * cell) / 2 - 4 * dp;
        body.clear();
        int r = rows / 2;
        for (int i = 0; i < 4; i++) body.add(new int[]{5 - i, r});
        dir = new int[]{1, 0};
        turns.clear();
        grow = 0;
        acc = 0;
        started = false;
        placeFood();
    }

    private void placeFood() {
        while (true) {
            int[] f = {rnd.nextInt(COLS), rnd.nextInt(rows)};
            boolean hit = false;
            for (int[] b : body) if (b[0] == f[0] && b[1] == f[1]) { hit = true; break; }
            if (!hit) { food = f; return; }
        }
    }

    @Override protected void step(float dt, boolean over) {
        eatFlash = Math.max(0, eatFlash - dt * 3);
        if (over || !started) return;
        acc += dt;
        float interval = Math.max(0.075f, 0.15f - body.size() * 0.0018f);
        while (acc >= interval && !this.over) {
            acc -= interval;
            tick();
        }
    }

    private void tick() {
        if (!turns.isEmpty()) dir = turns.poll();
        int[] h = body.get(0);
        int[] n = {h[0] + dir[0], h[1] + dir[1]};
        if (n[0] < 0 || n[1] < 0 || n[0] >= COLS || n[1] >= rows) { gameOver(false); return; }
        for (int i = 0; i < body.size() - (grow > 0 ? 0 : 1); i++) {
            int[] b = body.get(i);
            if (b[0] == n[0] && b[1] == n[1]) { gameOver(false); return; }
        }
        body.add(0, n);
        if (n[0] == food[0] && n[1] == food[1]) {
            score++;
            grow += 2;
            eatFlash = 1;
            placeFood();
        }
        if (grow > 0) grow--;
        else body.remove(body.size() - 1);
    }

    @Override protected boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sx = e.getX();
                sy = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = e.getX() - sx, dy = e.getY() - sy, min = 22 * dp;
                if (Math.abs(dx) < min && Math.abs(dy) < min) return true;
                int[] d = Math.abs(dx) > Math.abs(dy) ? new int[]{dx > 0 ? 1 : -1, 0} : new int[]{0, dy > 0 ? 1 : -1};
                int[] last = turns.isEmpty() ? dir : turns.peekLast();
                if (d[0] != -last[0] || d[1] != -last[1]) {
                    if ((d[0] != last[0] || d[1] != last[1]) && turns.size() < 2) turns.add(d);
                    started = true;
                }
                sx = e.getX();
                sy = e.getY();
                return true;
        }
        return true;
    }

    @Override protected void render(Canvas c) {
        c.drawColor(0xFF12261B);
        hud(c, 0xFFFFFFFF, 0xFF86B79A);
        roundRect(c, left - 4 * dp, top - 4 * dp, left + COLS * cell + 4 * dp, top + rows * cell + 4 * dp, 10 * dp, 0xFF0C1C13);
        for (int r = 0; r < rows; r++) for (int col = 0; col < COLS; col++) {
            fill.setColor((r + col) % 2 == 0 ? 0xFF1E3B2A : 0xFF22432F);
            c.drawRect(left + col * cell, top + r * cell, left + (col + 1) * cell, top + (r + 1) * cell, fill);
        }

        // apple
        float fx = left + food[0] * cell + cell / 2, fy = top + food[1] * cell + cell / 2;
        fill.setColor(0xFFE8505B);
        c.drawCircle(fx, fy + cell * 0.04f, cell * 0.38f, fill);
        fill.setColor(0x66FFFFFF);
        c.drawCircle(fx - cell * 0.13f, fy - cell * 0.08f, cell * 0.1f, fill);
        roundRect(c, fx + cell * 0.02f, fy - cell * 0.48f, fx + cell * 0.28f, fy - cell * 0.32f, cell * 0.08f, 0xFF5CC96B);

        // snake, head last so it sits on top
        int n = body.size();
        for (int i = n - 1; i >= 0; i--) {
            int[] b = body.get(i);
            float k = n <= 1 ? 0 : (float) i / (n - 1);
            int col = blend(0xFF9BE15D, 0xFF3F9B4A, k);
            if (i == 0 && eatFlash > 0) col = shade(col, 1 + eatFlash * 0.4f);
            float inset = cell * (i == 0 ? 0.04f : 0.1f);
            roundRect(c, left + b[0] * cell + inset, top + b[1] * cell + inset,
                    left + (b[0] + 1) * cell - inset, top + (b[1] + 1) * cell - inset, cell * 0.32f, col);
        }
        int[] h = body.get(0);
        float hx = left + h[0] * cell + cell / 2, hy = top + h[1] * cell + cell / 2;
        float ox = dir[0] * cell * 0.14f, oy = dir[1] * cell * 0.14f, px = -dir[1] * cell * 0.2f, py = dir[0] * cell * 0.2f;
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(hx + ox + px, hy + oy + py, cell * 0.14f, fill);
        c.drawCircle(hx + ox - px, hy + oy - py, cell * 0.14f, fill);
        fill.setColor(0xFF10251A);
        c.drawCircle(hx + ox * 1.5f + px, hy + oy * 1.5f + py, cell * 0.07f, fill);
        c.drawCircle(hx + ox * 1.5f - px, hy + oy * 1.5f - py, cell * 0.07f, fill);

        if (!started && !over) {
            text.setColor(0xFFFFFFFF);
            text.setTextSize(16 * dp);
            c.drawText("Swipe to start", getWidth() / 2f, top + rows * cell * 0.3f, text);
        }
    }

    private static int blend(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
