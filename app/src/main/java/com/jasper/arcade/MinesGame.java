package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;

import java.util.ArrayDeque;
import java.util.Random;

/** Clear the field without digging up a mine. Tap to dig, hold (or Flag mode) to flag. */
final class MinesGame extends GameView {
    private static final int COLS = 9, ROWS = 11, MINES = 15;
    private final boolean[][] mine = new boolean[ROWS][COLS], open = new boolean[ROWS][COLS], flag = new boolean[ROWS][COLS];
    private final int[][] near = new int[ROWS][COLS];
    private final Random rnd = new Random();
    private boolean placed, flagMode, longDone, lost;
    private int boomR = -1, boomC = -1, flags;
    private float cell, left, top, timer, downX, downY, btnT;
    private final Path path = new Path();

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            int[] rc = cellAt(downX, downY);
            if (rc != null && !open[rc[0]][rc[1]]) {
                longDone = true;
                toggleFlag(rc[0], rc[1]);
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
        }
    };

    MinesGame(Context c) { super(c, "mines", true); }

    @Override protected String scoreText(int s) { return s + "s"; }

    @Override protected void reset() {
        cell = Math.min((getWidth() - 16 * dp) / COLS, (getHeight() - 160 * dp) / ROWS);
        left = (getWidth() - cell * COLS) / 2;
        top = 82 * dp;
        btnT = top + cell * ROWS + 14 * dp;
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            mine[r][c] = open[r][c] = flag[r][c] = false;
            near[r][c] = 0;
        }
        placed = lost = false;
        flags = 0;
        timer = 0;
        boomR = boomC = -1;
    }

    private void plant(int sr, int sc) {
        int n = 0;
        while (n < MINES) {
            int r = rnd.nextInt(ROWS), c = rnd.nextInt(COLS);
            if (mine[r][c] || (Math.abs(r - sr) <= 1 && Math.abs(c - sc) <= 1)) continue;
            mine[r][c] = true;
            n++;
        }
        for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) {
            int k = 0;
            for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
                int rr = r + dr, cc = c + dc;
                if (rr >= 0 && cc >= 0 && rr < ROWS && cc < COLS && mine[rr][cc]) k++;
            }
            near[r][c] = k;
        }
        placed = true;
    }

    private void dig(int r, int c) {
        if (flag[r][c] || open[r][c]) return;
        if (!placed) plant(r, c);
        if (mine[r][c]) {
            boomR = r;
            boomC = c;
            lost = true;
            for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) if (mine[i][j]) open[i][j] = true;
            score = (int) timer;
            gameOver(false);
            return;
        }
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{r, c});
        while (!q.isEmpty()) {
            int[] p = q.poll();
            if (open[p[0]][p[1]] || flag[p[0]][p[1]]) continue;
            open[p[0]][p[1]] = true;
            if (near[p[0]][p[1]] != 0) continue;
            for (int dr = -1; dr <= 1; dr++) for (int dc = -1; dc <= 1; dc++) {
                int rr = p[0] + dr, cc = p[1] + dc;
                if (rr >= 0 && cc >= 0 && rr < ROWS && cc < COLS && !open[rr][cc]) q.add(new int[]{rr, cc});
            }
        }
        int shut = 0;
        for (int i = 0; i < ROWS; i++) for (int j = 0; j < COLS; j++) if (!open[i][j]) shut++;
        if (shut == MINES) {
            score = Math.max(1, (int) timer);
            gameOver(true);
        }
    }

    private void toggleFlag(int r, int c) {
        if (open[r][c]) return;
        flag[r][c] = !flag[r][c];
        flags += flag[r][c] ? 1 : -1;
    }

    private int[] cellAt(float x, float y) {
        int c = (int) Math.floor((x - left) / cell), r = (int) Math.floor((y - top) / cell);
        return r >= 0 && c >= 0 && r < ROWS && c < COLS ? new int[]{r, c} : null;
    }

    @Override protected void step(float dt, boolean over) {
        if (!over && placed) {
            timer += dt;
            score = (int) timer;
        }
    }

    @Override protected boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                longDone = false;
                if (cellAt(downX, downY) != null) postDelayed(longPress, 380);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(e.getX() - downX, e.getY() - downY) > 12 * dp) removeCallbacks(longPress);
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                if (longDone) return true;
                if (e.getY() >= btnT && e.getY() <= btnT + 44 * dp) {
                    flagMode = !flagMode;
                    return true;
                }
                int[] rc = cellAt(e.getX(), e.getY());
                if (rc == null) return true;
                if (flagMode) toggleFlag(rc[0], rc[1]);
                else dig(rc[0], rc[1]);
                return true;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                return true;
        }
        return true;
    }

    private static final int[] NUM = {0, 0xFF3B7DD8, 0xFF2E9E57, 0xFFE0463E, 0xFF6C4BE0, 0xFFB5462F, 0xFF1F9AA8, 0xFF333333, 0xFF777777};

    @Override protected void render(Canvas c) {
        c.drawColor(0xFF1B2131);
        float w = getWidth();
        // header: mines left, time
        text.setTextSize(26 * dp);
        text.setColor(0xFFFFFFFF);
        c.drawText((int) timer + "s", w / 2, 40 * dp, text);
        text.setTextSize(12 * dp);
        text.setColor(0xFF8C96B0);
        c.drawText("BEST " + (best == 0 ? "-" : best + "s") + "   ·   " + (MINES - flags) + " MINES LEFT", w / 2, 60 * dp, text);

        float g = Math.max(1, cell * 0.05f);
        for (int r = 0; r < ROWS; r++) for (int col = 0; col < COLS; col++) {
            float x = left + col * cell, y = top + r * cell;
            if (open[r][col]) {
                roundRect(c, x + g, y + g, x + cell - g, y + cell - g, cell * 0.14f, r == boomR && col == boomC ? 0xFFE8505B : 0xFFE4E9F2);
                if (mine[r][col]) drawMine(c, x + cell / 2, y + cell / 2);
                else if (near[r][col] > 0) {
                    text.setTextSize(cell * 0.55f);
                    text.setColor(NUM[near[r][col]]);
                    c.drawText(String.valueOf(near[r][col]), x + cell / 2, y + cell * 0.7f, text);
                }
            } else {
                roundRect(c, x + g, y + g, x + cell - g, y + cell - g, cell * 0.14f, 0xFF4B5876);
                roundRect(c, x + g, y + g, x + cell - g, y + cell - g * 3, cell * 0.14f, 0xFF6A7899);
                roundRect(c, x + g * 2, y + g * 2.5f, x + cell - g * 2, y + cell - g * 3, cell * 0.12f, 0xFF5D6B8A);
                if (flag[r][col]) drawFlag(c, x + cell / 2, y + cell / 2, lost && !mine[r][col]);
            }
        }

        // dig / flag switch
        float bw = Math.min(w - 32 * dp, 220 * dp), bx = (w - bw) / 2;
        roundRect(c, bx, btnT, bx + bw, btnT + 44 * dp, 22 * dp, 0xFF2A3350);
        roundRect(c, flagMode ? bx + bw / 2 : bx, btnT, flagMode ? bx + bw : bx + bw / 2, btnT + 44 * dp, 22 * dp, flagMode ? 0xFFE8505B : 0xFF4F7BE8);
        text.setTextSize(15 * dp);
        text.setColor(0xFFFFFFFF);
        c.drawText("Dig", bx + bw / 4, btnT + 28 * dp, text);
        c.drawText("Flag", bx + bw * 3 / 4, btnT + 28 * dp, text);
        if (!placed && !over) {
            text.setTextSize(12 * dp);
            text.setColor(0xFF8C96B0);
            c.drawText("Tap to dig. Hold a square to flag it.", w / 2, btnT + 64 * dp, text);
        }
    }

    private void drawMine(Canvas c, float x, float y) {
        fill.setColor(0xFF1C2230);
        fill.setStrokeWidth(cell * 0.08f);
        for (int a = 0; a < 4; a++) {
            double t = Math.PI / 4 * a;
            float dx = (float) Math.cos(t) * cell * 0.33f, dy = (float) Math.sin(t) * cell * 0.33f;
            c.drawLine(x - dx, y - dy, x + dx, y + dy, fill);
        }
        c.drawCircle(x, y, cell * 0.22f, fill);
        fill.setColor(0xCCFFFFFF);
        c.drawCircle(x - cell * 0.07f, y - cell * 0.07f, cell * 0.06f, fill);
    }

    private void drawFlag(Canvas c, float x, float y, boolean wrong) {
        fill.setColor(0xFFE4E9F2);
        c.drawRect(x - cell * 0.04f, y - cell * 0.28f, x + cell * 0.03f, y + cell * 0.26f, fill);
        c.drawRect(x - cell * 0.18f, y + cell * 0.22f, x + cell * 0.16f, y + cell * 0.28f, fill);
        path.reset();
        path.moveTo(x + cell * 0.03f, y - cell * 0.3f);
        path.lineTo(x + cell * 0.32f, y - cell * 0.15f);
        path.lineTo(x + cell * 0.03f, y);
        path.close();
        fill.setColor(wrong ? 0xFF9AA3B5 : 0xFFE8505B);
        c.drawPath(path, fill);
    }
}
