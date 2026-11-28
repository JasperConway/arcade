package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Drag pieces onto an 8x8 board; full rows and columns clear. */
final class BlocksGame extends GameView {
    private static final int N = 8;
    private static final int[] PALETTE = {0xFFE8505B, 0xFFF59E42, 0xFFF7CF46, 0xFF5CC96B, 0xFF3FC1D9, 0xFF4F7BE8, 0xFF9B6BE8};
    private static final int[][][] SHAPES = {
            {{0, 0}},
            {{0, 0}, {0, 1}}, {{0, 0}, {1, 0}},
            {{0, 0}, {0, 1}, {0, 2}}, {{0, 0}, {1, 0}, {2, 0}},
            {{0, 0}, {0, 1}, {0, 2}, {0, 3}}, {{0, 0}, {1, 0}, {2, 0}, {3, 0}},
            {{0, 0}, {0, 1}, {0, 2}, {0, 3}, {0, 4}}, {{0, 0}, {1, 0}, {2, 0}, {3, 0}, {4, 0}},
            {{0, 0}, {0, 1}, {1, 0}, {1, 1}},
            {{0, 0}, {0, 1}, {0, 2}, {1, 0}, {1, 1}, {1, 2}, {2, 0}, {2, 1}, {2, 2}},
            {{0, 0}, {1, 0}, {1, 1}}, {{0, 0}, {0, 1}, {1, 0}}, {{0, 0}, {0, 1}, {1, 1}}, {{0, 1}, {1, 0}, {1, 1}},
            {{0, 0}, {1, 0}, {2, 0}, {2, 1}}, {{0, 0}, {0, 1}, {0, 2}, {1, 0}}, {{0, 0}, {0, 1}, {1, 1}, {2, 1}}, {{0, 2}, {1, 0}, {1, 1}, {1, 2}},
            {{0, 0}, {0, 1}, {0, 2}, {1, 1}}, {{0, 1}, {1, 0}, {1, 1}, {2, 1}},
            {{0, 1}, {0, 2}, {1, 0}, {1, 1}}, {{0, 0}, {0, 1}, {1, 1}, {1, 2}},
            {{0, 0}, {1, 0}, {2, 0}, {2, 1}, {2, 2}}, {{0, 0}, {0, 1}, {0, 2}, {1, 2}, {2, 2}},
    };

    private final Paint bg = new Paint(), ip = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ir = new RectF();
    private final Path ipath = new Path();
    private final float[] snowX = new float[40], snowY = new float[40], snowV = new float[40];
    private int bgH = -1;
    private float snowT;

    private void ice(Canvas c, float l, float t, float s, float glow, boolean dim) {
        Sprite.ice(c, ip, ir, ipath, l, t, s, glow, dim);
    }

    private static final class Piece {
        int[][] cells;
        int color, rows, cols;
    }

    private static final class Fade {
        int r, c, color;
        float t;
    }

    private static final class Pop {
        String s;
        float x, y, t;
        int color;
    }

    private final int[][] grid = new int[N][N];
    private final Piece[] tray = new Piece[3];
    private final List<Fade> fades = new ArrayList<>();
    private final List<Pop> pops = new ArrayList<>();
    private final Random rnd = new Random();
    private int drag = -1, streak;
    private float fx, fy;
    private float boardL, boardT, cell, trayT, overDelay = -1;

    BlocksGame(Context c) { super(c, "blocks", false); }

    @Override protected void reset() {
        for (int[] row : grid) java.util.Arrays.fill(row, 0);
        fades.clear();
        pops.clear();
        streak = 0;
        drag = -1;
        overDelay = -1;
        refill();
        layout();
    }

    private void layout() {
        float w = getWidth(), h = getHeight(), hudH = 74 * dp, trayH = 118 * dp;
        float board = Math.min(w - 20 * dp, h - hudH - trayH - 16 * dp);
        cell = board / N;
        boardL = (w - board) / 2;
        boardT = hudH + Math.max(0, (h - hudH - trayH - board) / 2);
        trayT = boardT + board + 14 * dp;
    }

    private void refill() {
        for (int i = 0; i < 3; i++) {
            Piece p = new Piece();
            p.cells = SHAPES[rnd.nextInt(SHAPES.length)];
            p.color = PALETTE[rnd.nextInt(PALETTE.length)];
            for (int[] cc : p.cells) {
                p.rows = Math.max(p.rows, cc[0] + 1);
                p.cols = Math.max(p.cols, cc[1] + 1);
            }
            tray[i] = p;
        }
    }

    private boolean fits(Piece p, int r, int c) {
        for (int[] cc : p.cells) {
            int rr = r + cc[0], c2 = c + cc[1];
            if (rr < 0 || c2 < 0 || rr >= N || c2 >= N || grid[rr][c2] != 0) return false;
        }
        return true;
    }

    private boolean anyFits() {
        for (Piece p : tray) {
            if (p == null) continue;
            for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (fits(p, r, c)) return true;
        }
        return false;
    }

    /** Where the dragged piece would land: {row, col} or null. */
    private int[] target() {
        if (drag < 0) return null;
        Piece p = tray[drag];
        float left = fx - p.cols * cell / 2, top = fy - liftY() - p.rows * cell / 2;
        int c = Math.round((left - boardL) / cell), r = Math.round((top - boardT) / cell);
        return fits(p, r, c) ? new int[]{r, c} : null;
    }

    private float liftY() { return 64 * dp; }

    @Override protected void step(float dt, boolean over) {
        snowT += dt;
        for (int i = 0; i < snowY.length; i++) {
            snowY[i] += snowV[i] * dt;
            if (snowY[i] > getHeight()) { snowY[i] = -4 * dp; snowX[i] = (float) Math.random() * getWidth(); }
        }
        for (int i = fades.size() - 1; i >= 0; i--) if ((fades.get(i).t += dt * 3.5f) >= 1) fades.remove(i);
        for (int i = pops.size() - 1; i >= 0; i--) if ((pops.get(i).t += dt * 1.1f) >= 1) pops.remove(i);
        if (overDelay >= 0 && !over) {
            overDelay -= dt;
            if (overDelay < 0) gameOver(false);
        }
    }

    @Override protected boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (overDelay >= 0) return true;
                if (e.getY() > trayT - 12 * dp) {
                    int slot = (int) (e.getX() / (getWidth() / 3f));
                    if (slot >= 0 && slot < 3 && tray[slot] != null) drag = slot;
                }
                fx = e.getX();
                fy = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                fx = e.getX();
                fy = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                int[] t = target();
                if (t != null && e.getActionMasked() == MotionEvent.ACTION_UP) place(t[0], t[1]);
                drag = -1;
                return true;
        }
        return true;
    }

    private void place(int r, int c) {
        Piece p = tray[drag];
        for (int[] cc : p.cells) grid[r + cc[0]][c + cc[1]] = p.color;
        score += p.cells.length;
        tray[drag] = null;

        List<Integer> rows = new ArrayList<>(), cols = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            boolean fr = true, fc = true;
            for (int j = 0; j < N; j++) {
                if (grid[i][j] == 0) fr = false;
                if (grid[j][i] == 0) fc = false;
            }
            if (fr) rows.add(i);
            if (fc) cols.add(i);
        }
        int lines = rows.size() + cols.size();
        if (lines > 0) {
            boolean[][] gone = new boolean[N][N];
            for (int rr : rows) for (int j = 0; j < N; j++) gone[rr][j] = true;
            for (int cc : cols) for (int j = 0; j < N; j++) gone[j][cc] = true;
            for (int i = 0; i < N; i++) for (int j = 0; j < N; j++) if (gone[i][j]) {
                Fade f = new Fade();
                f.r = i;
                f.c = j;
                f.color = grid[i][j];
                fades.add(f);
                grid[i][j] = 0;
            }
            streak++;
            int gain = 10 * lines * lines + (streak > 1 ? 10 * streak : 0);
            score += gain;
            pop("+" + gain, boardL + (c + p.cols / 2f) * cell, boardT + r * cell, 0xFFFFFFFF);
            if (lines > 1) pop(lines + " lines!", getWidth() / 2f, boardT + N * cell / 2, 0xFFF7CF46);
            else if (streak > 1) pop("Combo x" + streak, getWidth() / 2f, boardT + N * cell / 2, 0xFFF7CF46);
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        } else {
            streak = 0;
        }
        if (tray[0] == null && tray[1] == null && tray[2] == null) refill();
        if (!anyFits()) overDelay = 0.7f;
    }

    private void pop(String s, float x, float y, int color) {
        Pop p = new Pop();
        p.s = s;
        p.x = x;
        p.y = y;
        p.color = color;
        pops.add(p);
    }

    @Override protected void render(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (bgH != getHeight()) {
            bgH = getHeight();
            bg.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF86C4EC, 0xFFC4E8FA, 0xFFA8D9F4}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
            for (int k = 0; k < snowX.length; k++) {
                snowX[k] = (float) Math.random() * w;
                snowY[k] = (float) Math.random() * h;
                snowV[k] = (10 + (float) Math.random() * 22) * dp;
            }
        }
        c.drawRect(0, 0, w, h, bg);
        // big faint flakes in the corners, then falling snow
        Sprite.flake(c, ip, w * 0.08f, h * 0.18f, 26 * dp, 0x40FFFFFF);
        Sprite.flake(c, ip, w * 0.93f, h * 0.08f, 18 * dp, 0x38FFFFFF);
        Sprite.flake(c, ip, w * 0.9f, h * 0.9f, 30 * dp, 0x33FFFFFF);
        Sprite.flake(c, ip, w * 0.1f, h * 0.95f, 16 * dp, 0x33FFFFFF);
        for (int k = 0; k < snowX.length; k++) {
            ip.setColor(k % 3 == 0 ? 0xDDFFFFFF : 0x99FFFFFF);
            float sway = (float) Math.sin(snowT * 1.3f + k) * 6 * dp;
            c.drawCircle(snowX[k] + sway, snowY[k], (k % 4 == 0 ? 2.2f : 1.3f) * dp, ip);
        }

        // score with a soft navy drop
        text.setTextSize(30 * dp);
        text.setColor(0x552A5A8C);
        c.drawText(String.valueOf(score), w / 2, 45.5f * dp, text);
        text.setColor(0xFFFFFFFF);
        c.drawText(String.valueOf(score), w / 2, 44 * dp, text);
        text.setTextSize(12 * dp);
        text.setColor(0xFF3C6E9E);
        c.drawText("BEST " + (best == 0 ? "-" : String.valueOf(best)), w / 2, 62 * dp, text);

        float board = cell * N, pad = 5 * dp;
        roundRect(c, boardL - pad - 2 * dp, boardT - pad - 2 * dp, boardL + board + pad + 2 * dp, boardT + board + pad + 2 * dp, 12 * dp, 0x66FFFFFF);
        roundRect(c, boardL - pad, boardT - pad, boardL + board + pad, boardT + board + pad, 10 * dp, 0xFF182756);

        // which lines the dragged piece would finish
        int[] t = target();
        boolean[] litR = new boolean[N], litC = new boolean[N];
        if (t != null) {
            Piece p = tray[drag];
            int[][] g = new int[N][N];
            for (int i = 0; i < N; i++) g[i] = grid[i].clone();
            for (int[] cc : p.cells) g[t[0] + cc[0]][t[1] + cc[1]] = 1;
            for (int i = 0; i < N; i++) {
                boolean fr = true, fc = true;
                for (int j = 0; j < N; j++) {
                    if (g[i][j] == 0) fr = false;
                    if (g[j][i] == 0) fc = false;
                }
                litR[i] = fr;
                litC[i] = fc;
            }
        }

        float gap = Math.max(1, cell * 0.04f);
        for (int r = 0; r < N; r++) for (int col = 0; col < N; col++) {
            float x = boardL + col * cell + gap, y = boardT + r * cell + gap, s = cell - gap * 2;
            int v = grid[r][col];
            boolean lit = litR[r] || litC[col];
            if (v != 0) ice(c, x, y, s, lit ? 0.6f : 0, false);
            else roundRect(c, x, y, x + s, y + s, s * 0.1f, lit ? 0xFF3D62B8 : 0xFF203470);
        }
        for (Fade f : fades) {
            float k = 1 - f.t, s = (cell - gap * 2) * (0.6f + 0.4f * k), x = boardL + f.c * cell + cell / 2 - s / 2, y = boardT + f.r * cell + cell / 2 - s / 2;
            ip.setAlpha(255);
            ice(c, x, y, s, f.t, false);
            // shards flying out
            ip.setColor(Sprite.mix(0x00FFFFFF, 0xEEFFFFFF, k));
            float d = f.t * cell * 0.7f, cx = x + s / 2, cy = y + s / 2;
            c.drawCircle(cx - d, cy - d, 1.6f * dp, ip);
            c.drawCircle(cx + d, cy - d * 0.6f, 1.3f * dp, ip);
            c.drawCircle(cx + d * 0.5f, cy + d, 1.5f * dp, ip);
        }

        // ghost of where it will land
        if (t != null) {
            Piece p = tray[drag];
            for (int[] cc : p.cells) {
                float x = boardL + (t[1] + cc[1]) * cell + gap, y = boardT + (t[0] + cc[0]) * cell + gap;
                roundRect(c, x, y, x + cell - gap * 2, y + cell - gap * 2, cell * 0.12f, 0x669FE0FF);
            }
        }

        // tray
        float slotW = w / 3f, trayH = h - trayT;
        for (int i = 0; i < 3; i++) {
            Piece p = tray[i];
            if (p == null || i == drag) continue;
            float tc = Math.min(cell * 0.55f, Math.min((slotW - 14 * dp) / 5, (trayH - 14 * dp) / 5));
            float x = i * slotW + (slotW - p.cols * tc) / 2, y = trayT + (trayH - p.rows * tc) / 2;
            boolean ok = false;
            for (int r = 0; r < N && !ok; r++) for (int col = 0; col < N && !ok; col++) ok = fits(p, r, col);
            for (int[] cc : p.cells) ice(c, x + cc[1] * tc + 0.5f, y + cc[0] * tc + 0.5f, tc - 1, 0, !ok);
        }

        // the piece under your finger, lifted so you can see it
        if (drag >= 0) {
            Piece p = tray[drag];
            float left = fx - p.cols * cell / 2, top = fy - liftY() - p.rows * cell / 2;
            for (int[] cc : p.cells) ice(c, left + cc[1] * cell + gap, top + cc[0] * cell + gap, cell - gap * 2, 0, false);
        }

        for (Pop p : pops) {
            int a = (int) (255 * (1 - p.t));
            text.setTextSize((p.s.startsWith("+") ? 20 : 26) * dp);
            text.setColor((a / 3) << 24 | 0x1E3A6E);
            c.drawText(p.s, p.x, p.y - p.t * 40 * dp + 1.5f * dp, text);
            text.setColor(a << 24 | 0xFFFFFF);
            c.drawText(p.s, p.x, p.y - p.t * 40 * dp, text);
        }
    }
}
