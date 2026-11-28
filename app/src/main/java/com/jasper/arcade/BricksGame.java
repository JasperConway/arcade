package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;

/** Drag the paddle, bounce the ball, break every brick. */
final class BricksGame extends GameView {
    private static final int ROWS = 6, COLS = 7;
    private static final int[] ROW_COLORS = {0xFFE8505B, 0xFFF59E42, 0xFFF7CF46, 0xFF5CC96B, 0xFF3FC1D9, 0xFF9B6BE8};
    private final int[][] hits = new int[ROWS][COLS];
    private float padX, padY, padW, bx, by, vx, vy, r, brickW, brickH, gridT, flash;
    private boolean stuck;
    private int lives, level;

    BricksGame(Context c) { super(c, "bricks", false); }

    @Override protected void reset() {
        lives = 3;
        level = 1;
        layout();
        fillBricks();
        serve();
    }

    private void layout() {
        padW = 72 * dp;
        padY = getHeight() - 56 * dp;
        padX = getWidth() / 2f;
        r = 7 * dp;
        brickW = (getWidth() - 16 * dp) / COLS;
        brickH = 18 * dp;
        gridT = 92 * dp;
    }

    private void fillBricks() {
        for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) hits[i][j] = level >= 3 && i < 2 ? 2 : 1;
    }

    private void serve() {
        stuck = true;
        bx = padX;
        by = padY - r - 1;
    }

    private float speed() { return (250 + level * 30) * dp; }

    private void launch() {
        stuck = false;
        double a = Math.toRadians(-60 - Math.random() * 60);
        vx = (float) Math.cos(a) * speed();
        vy = (float) Math.sin(a) * speed();
    }

    @Override protected void step(float dt, boolean over) {
        flash = Math.max(0, flash - dt * 4);
        if (over) return;
        if (stuck) {
            bx = padX;
            by = padY - r - 1;
            return;
        }
        // sub-steps so a fast ball can't skip through a brick
        int n = 3;
        for (int k = 0; k < n && !this.over; k++) advance(dt / n);
    }

    private void advance(float dt) {
        float w = getWidth();
        bx += vx * dt;
        by += vy * dt;
        if (bx < r) { bx = r; vx = Math.abs(vx); }
        if (bx > w - r) { bx = w - r; vx = -Math.abs(vx); }
        if (by < 76 * dp + r) { by = 76 * dp + r; vy = Math.abs(vy); }

        // paddle: bounce angle depends on where it hits
        if (vy > 0 && by + r >= padY && by + r <= padY + 14 * dp && bx > padX - padW / 2 - r && bx < padX + padW / 2 + r) {
            float off = (bx - padX) / (padW / 2);
            double a = Math.toRadians(-90 + off * 60);
            vx = (float) Math.cos(a) * speed();
            vy = (float) Math.sin(a) * speed();
            by = padY - r;
        }

        float left = (w - brickW * COLS) / 2;
        for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) {
            if (hits[i][j] == 0) continue;
            float l = left + j * brickW, t = gridT + i * brickH, rr = l + brickW, b = t + brickH;
            if (bx + r < l || bx - r > rr || by + r < t || by - r > b) continue;
            float ox = Math.min(bx + r - l, rr - (bx - r)), oy = Math.min(by + r - t, b - (by - r));
            if (ox < oy) vx = -vx; else vy = -vy;
            hits[i][j]--;
            if (hits[i][j] == 0) score += 10 * (ROWS - i);
            flash = 1;
            if (cleared()) {
                level++;
                fillBricks();
                serve();
            }
            return;
        }

        if (by - r > getHeight()) {
            lives--;
            if (lives <= 0) gameOver(false);
            else serve();
        }
    }

    private boolean cleared() {
        for (int[] row : hits) for (int v : row) if (v > 0) return false;
        return true;
    }

    @Override protected boolean touch(MotionEvent e) {
        float half = padW / 2;
        padX = Math.max(half, Math.min(getWidth() - half, e.getX()));
        if (e.getActionMasked() == MotionEvent.ACTION_UP && stuck) launch();
        return true;
    }

    @Override protected void render(Canvas c) {
        float w = getWidth();
        c.drawColor(0xFF161C2E);
        hud(c, 0xFFFFFFFF, 0xFF8C96B0);
        fill.setColor(0xFFE8505B);
        for (int i = 0; i < lives; i++) c.drawCircle(18 * dp + i * 16 * dp, 40 * dp, 5 * dp, fill);
        text.setTextSize(12 * dp);
        text.setColor(0xFF8C96B0);
        c.drawText("LEVEL " + level, w - 40 * dp, 44 * dp, text);
        fill.setColor(0xFF232B42);
        c.drawRect(0, 76 * dp - 2 * dp, w, 76 * dp, fill);

        float left = (w - brickW * COLS) / 2, g = 2 * dp;
        for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) {
            if (hits[i][j] == 0) continue;
            float l = left + j * brickW + g, t = gridT + i * brickH + g;
            int col = hits[i][j] > 1 ? shade(ROW_COLORS[i], 0.7f) : ROW_COLORS[i];
            roundRect(c, l, t, l + brickW - g * 2, t + brickH - g * 2, 4 * dp, shade(col, 0.72f));
            roundRect(c, l, t, l + brickW - g * 2, t + brickH - g * 3, 4 * dp, col);
            roundRect(c, l + 3 * dp, t + 2 * dp, l + brickW - g * 2 - 3 * dp, t + 5 * dp, 2 * dp, shade(col, 1.3f));
        }

        roundRect(c, padX - padW / 2, padY, padX + padW / 2, padY + 12 * dp, 6 * dp, 0xFFDDE3F5);
        roundRect(c, padX - padW / 2 + 4 * dp, padY + 2 * dp, padX + padW / 2 - 4 * dp, padY + 5 * dp, 2 * dp, 0xFFFFFFFF);
        fill.setColor(flash > 0 ? 0xFFFFF3C4 : 0xFFFFFFFF);
        c.drawCircle(bx, by, r, fill);

        if (stuck && !over) {
            text.setTextSize(14 * dp);
            text.setColor(0xFFFFFFFF);
            c.drawText("Drag to move, lift to launch", w / 2, padY - 60 * dp, text);
        }
    }
}
