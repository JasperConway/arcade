package com.jasper.arcade;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Shared character art. */
final class Sprite {
    /**
     * Spring Up's hero: a round green sprout with a leaf and big eyes.
     * squash: 1 = normal, &lt;1 = squashed on landing. look: -1 left .. 1 right.
     */
    static void blob(Canvas c, Paint p, RectF r, float x, float y, float s, float squash, float look) {
        float w = s * (2 - squash), h = s * squash;
        // leaf
        p.setColor(0xFF2E8B57);
        r.set(x - s * 0.1f, y - h - s * 0.55f, x + s * 0.55f, y - h + s * 0.05f);
        c.drawOval(r, p);
        // body
        p.setColor(0xFF1F7A45);
        r.set(x - w, y - h + s * 0.08f, x + w, y + h + s * 0.08f);
        c.drawOval(r, p);
        p.setColor(0xFF5CC96B);
        r.set(x - w, y - h, x + w, y + h);
        c.drawOval(r, p);
        p.setColor(0xFF8FE39A);
        r.set(x - w * 0.6f, y - h * 0.85f, x + w * 0.1f, y - h * 0.35f);
        c.drawOval(r, p);
        // eyes
        float ex = s * 0.38f, ey = y - h * 0.12f, er = s * 0.28f;
        p.setColor(0xFFFFFFFF);
        c.drawCircle(x - ex, ey, er, p);
        c.drawCircle(x + ex, ey, er, p);
        p.setColor(0xFF1C2230);
        float lx = look * er * 0.4f;
        c.drawCircle(x - ex + lx, ey + er * 0.1f, er * 0.5f, p);
        c.drawCircle(x + ex + lx, ey + er * 0.1f, er * 0.5f, p);
        // cheeks
        p.setColor(0x66FF8FA3);
        c.drawCircle(x - s * 0.72f, y + h * 0.25f, s * 0.16f, p);
        c.drawCircle(x + s * 0.72f, y + h * 0.25f, s * 0.16f, p);
    }

    /** A frosted ice cube: light top-left bevel, deeper bottom, glossy diagonal streaks. */
    static void ice(Canvas c, Paint p, RectF r, Path path, float l, float t, float s, float glow, boolean dim) {
        float rad = s * 0.13f, e = Math.max(1, s * 0.09f);
        int edge = dim ? 0xFF6F8299 : 0xFF4A9FD4, light = dim ? 0xFFCED6E0 : 0xFFF4FDFF;
        int face = dim ? 0xFFA0ACBB : 0xFFA9E4F8, lower = dim ? 0xFF919EAF : 0xFF8AD2F1;
        if (glow > 0) {
            face = mix(face, 0xFFFFFFFF, glow * 0.7f);
            lower = mix(lower, 0xFFFFFFFF, glow * 0.7f);
            edge = mix(edge, 0xFFFFFFFF, glow * 0.5f);
        }
        rr(c, p, r, l, t, l + s, t + s, rad, edge);
        rr(c, p, r, l, t, l + s - e, t + s - e, rad, light);
        rr(c, p, r, l + e, t + e, l + s - e, t + s - e, rad * 0.7f, face);
        rr(c, p, r, l + e, t + s * 0.52f, l + s - e, t + s - e, rad * 0.7f, lower);
        // big gloss streak across the top-left
        path.reset();
        path.moveTo(l + e, t + s * 0.6f);
        path.lineTo(l + s * 0.6f, t + e);
        path.lineTo(l + s * 0.8f, t + e);
        path.lineTo(l + e, t + s * 0.8f);
        path.close();
        p.setColor(0x60FFFFFF);
        c.drawPath(path, p);
        // thin streak lower right
        path.reset();
        path.moveTo(l + s * 0.42f, t + s - e);
        path.lineTo(l + s - e, t + s * 0.42f);
        path.lineTo(l + s - e, t + s * 0.52f);
        path.lineTo(l + s * 0.52f, t + s - e);
        path.close();
        p.setColor(0x38FFFFFF);
        c.drawPath(path, p);
        p.setColor(0xDDFFFFFF);
        c.drawCircle(l + e * 2.3f, t + e * 2.3f, e * 0.75f, p);
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        int al = (int) (((a >>> 24) & 255) * (1 - t) + ((b >>> 24) & 255) * t);
        return (al << 24) | (r << 16) | (g << 8) | bl;
    }

    static void rr(Canvas c, Paint p, RectF r, float l, float t, float rt, float b, float rad, int color) {
        r.set(l, t, rt, b);
        p.setColor(color);
        c.drawRoundRect(r, rad, rad, p);
    }

    /** Six-armed snowflake outline. */
    static void flake(Canvas c, Paint p, float x, float y, float s, int color) {
        p.setColor(color);
        p.setStrokeWidth(Math.max(1, s * 0.12f));
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int a = 0; a < 6; a++) {
            double t = Math.PI / 3 * a;
            float dx = (float) Math.cos(t), dy = (float) Math.sin(t);
            c.drawLine(x, y, x + dx * s, y + dy * s, p);
            float bx = x + dx * s * 0.6f, by = y + dy * s * 0.6f;
            double t1 = t + 0.7, t2 = t - 0.7;
            c.drawLine(bx, by, bx + (float) Math.cos(t1) * s * 0.3f, by + (float) Math.sin(t1) * s * 0.3f, p);
            c.drawLine(bx, by, bx + (float) Math.cos(t2) * s * 0.3f, by + (float) Math.sin(t2) * s * 0.3f, p);
        }
    }

    private Sprite() {}
}
