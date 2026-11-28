package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Swipe to slide every tile; equal tiles merge and double. */
final class DoublesGame extends GameView {
    private static final int N = 4;
    private static final float SLIDE = 0.11f;

    private static final class Tile {
        int v, r, c;
        float fromR, fromC;
        boolean dying, born, merged;
    }

    private final List<Tile> tiles = new ArrayList<>();
    private final Random rnd = new Random();
    private float since = 1, sx, sy, left, top, size, cell, bannerT;
    private boolean swiped, shownWin;

    DoublesGame(Context c) { super(c, "doubles", false); }

    @Override protected void reset() {
        size = Math.min(getWidth() - 24 * dp, getHeight() - 170 * dp);
        cell = size / N;
        left = (getWidth() - size) / 2;
        top = 96 * dp + Math.max(0, (getHeight() - 96 * dp - size) / 2 - 30 * dp);
        tiles.clear();
        shownWin = false;
        bannerT = 0;
        spawn();
        spawn();
        since = 1;
    }

    private Tile at(int r, int c) {
        for (Tile t : tiles) if (!t.dying && t.r == r && t.c == c) return t;
        return null;
    }

    private void spawn() {
        List<int[]> free = new ArrayList<>();
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) if (at(r, c) == null) free.add(new int[]{r, c});
        if (free.isEmpty()) return;
        int[] p = free.get(rnd.nextInt(free.size()));
        Tile t = new Tile();
        t.v = rnd.nextInt(10) == 0 ? 4 : 2;
        t.r = p[0];
        t.c = p[1];
        t.fromR = t.r;
        t.fromC = t.c;
        t.born = true;
        tiles.add(t);
    }

    private void move(int dr, int dc) {
        for (int i = tiles.size() - 1; i >= 0; i--) if (tiles.get(i).dying) tiles.remove(i);
        for (Tile t : tiles) { t.fromR = t.r; t.fromC = t.c; t.born = false; t.merged = false; }
        boolean moved = false;
        List<Tile> mergedNow = new ArrayList<>();
        for (int i = 0; i < N; i++) {
            for (int j = 0; j < N; j++) {
                int r = dr == 1 ? N - 1 - i : i, c = dc == 1 ? N - 1 - j : j;
                if (dr != 0) { r = dr == 1 ? N - 1 - j : j; c = i; }
                Tile t = at(r, c);
                if (t == null) continue;
                int nr = r, nc = c;
                while (true) {
                    int tr = nr + dr, tc = nc + dc;
                    if (tr < 0 || tc < 0 || tr >= N || tc >= N) break;
                    Tile o = at(tr, tc);
                    if (o == null) { nr = tr; nc = tc; continue; }
                    if (o.v == t.v && !mergedNow.contains(o)) {
                        Tile m = new Tile();
                        m.v = t.v * 2;
                        m.r = tr;
                        m.c = tc;
                        m.fromR = tr;
                        m.fromC = tc;
                        m.merged = true;
                        t.dying = true;
                        o.dying = true;
                        t.r = tr;
                        t.c = tc;
                        tiles.add(m);
                        mergedNow.add(m);
                        score += m.v;
                        moved = true;
                        if (m.v == 2048 && !shownWin) { shownWin = true; bannerT = 2.2f; }
                    }
                    break;
                }
                if (!t.dying && (nr != r || nc != c)) {
                    t.r = nr;
                    t.c = nc;
                    moved = true;
                }
            }
        }
        if (!moved) return;
        since = 0;
        spawn();
        if (!canMove()) gameOver(false);
    }

    private boolean canMove() {
        for (int r = 0; r < N; r++) for (int c = 0; c < N; c++) {
            Tile t = at(r, c);
            if (t == null) return true;
            Tile right = c + 1 < N ? at(r, c + 1) : null, down = r + 1 < N ? at(r + 1, c) : null;
            if ((right != null && right.v == t.v) || (down != null && down.v == t.v)) return true;
        }
        return false;
    }

    @Override protected void step(float dt, boolean over) {
        since += dt;
        bannerT = Math.max(0, bannerT - dt);
    }

    @Override protected boolean touch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sx = e.getX();
                sy = e.getY();
                swiped = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (swiped) return true;
                float dx = e.getX() - sx, dy = e.getY() - sy;
                if (Math.max(Math.abs(dx), Math.abs(dy)) < 24 * dp) return true;
                swiped = true;
                if (Math.abs(dx) > Math.abs(dy)) move(0, dx > 0 ? 1 : -1);
                else move(dy > 0 ? 1 : -1, 0);
                return true;
        }
        return true;
    }

    private static int bg(int v) {
        switch (v) {
            case 2: return 0xFFF2F4FF;
            case 4: return 0xFFDCE3FF;
            case 8: return 0xFFFFC27A;
            case 16: return 0xFFFFA25C;
            case 32: return 0xFFFF7E5F;
            case 64: return 0xFFF2545B;
            case 128: return 0xFFFFD45C;
            case 256: return 0xFFF7C23A;
            case 512: return 0xFF9BE15D;
            case 1024: return 0xFF3FC1D9;
            case 2048: return 0xFF9B5DE5;
            default: return 0xFF6C4BE0;
        }
    }

    @Override protected void render(Canvas c) {
        c.drawColor(0xFF1A2033);
        hud(c, 0xFFFFFFFF, 0xFF8C96B0);
        float pad = 6 * dp;
        roundRect(c, left - pad, top - pad, left + size + pad, top + size + pad, 14 * dp, 0xFF262F4A);
        float gap = 5 * dp;
        for (int r = 0; r < N; r++) for (int col = 0; col < N; col++)
            roundRect(c, left + col * cell + gap, top + r * cell + gap, left + (col + 1) * cell - gap, top + (r + 1) * cell - gap, 9 * dp, 0xFF323C5C);

        float k = Math.min(1, since / SLIDE);
        k = 1 - (1 - k) * (1 - k);
        // sliding tiles first, then new/merged ones once the slide lands
        for (Tile t : tiles) {
            if (t.born || t.merged) continue;
            if (t.dying && since >= SLIDE) continue;
            float r = t.fromR + (t.r - t.fromR) * k, col = t.fromC + (t.c - t.fromC) * k;
            drawTile(c, t.v, r, col, 1);
        }
        for (Tile t : tiles) {
            if (!(t.born || t.merged) || since < SLIDE) continue;
            float a = Math.min(1, (since - SLIDE) / 0.12f);
            float s = t.born ? a : 1 + 0.16f * (float) Math.sin(Math.PI * a);
            drawTile(c, t.v, t.r, t.c, s);
        }

        if (bannerT > 0) {
            text.setTextSize(30 * dp);
            text.setColor(0xFFF7CF46);
            c.drawText("2048!  Keep going", getWidth() / 2f, top - 16 * dp, text);
        } else if (score == 0) {
            text.setTextSize(13 * dp);
            text.setColor(0xFF8C96B0);
            c.drawText("Swipe to slide. Matching numbers merge.", getWidth() / 2f, top + size + 34 * dp, text);
        }
    }

    private void drawTile(Canvas c, int v, float r, float col, float scale) {
        float gap = 5 * dp, s = (cell - gap * 2) * scale;
        float cx = left + col * cell + cell / 2, cy = top + r * cell + cell / 2;
        int color = bg(v);
        roundRect(c, cx - s / 2, cy - s / 2 + 2 * dp, cx + s / 2, cy + s / 2 + 2 * dp, 9 * dp, shade(color, 0.75f));
        roundRect(c, cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, 9 * dp, color);
        String label = String.valueOf(v);
        float ts = (label.length() <= 2 ? 0.42f : label.length() == 3 ? 0.34f : 0.27f) * cell * scale;
        text.setTextSize(ts);
        text.setColor(v <= 4 ? 0xFF3A4366 : 0xFFFFFFFF);
        c.drawText(label, cx, cy + ts * 0.36f, text);
    }
}
