package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Bounce from platform to platform, as high as you can. Tilt or hold a side to steer. */
final class SpringGame extends GameView implements SensorEventListener {
    private static final int NORMAL = 0, MOVING = 1, BREAKS = 2, SPRING = 3;

    private static final class Plat {
        float x, y, w, vx, fall;
        int type;
        boolean broken;
    }

    private final List<Plat> plats = new ArrayList<>();
    private final Random rnd = new Random();
    private final RectF rr = new RectF();
    private final Paint sky = new Paint();
    private float px, py, vx, vy, camY, startY, topY, nextY, squash = 1, look;
    private float tilt;
    private int hold;          // -1 left, 0 none, 1 right
    private boolean hasTilt;
    private SensorManager sensors;

    SpringGame(Context c) {
        super(c, "spring", false);
        sensors = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
    }

    @Override protected void onResumeGame() {
        Sensor a = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (a != null) hasTilt = sensors.registerListener(this, a, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onPauseGame() {
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent e) { tilt = e.values[0]; }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override protected void reset() {
        float w = getWidth(), h = getHeight();
        sky.setShader(new LinearGradient(0, 0, 0, h, 0xFF5BB8F5, 0xFFDDF3FF, Shader.TileMode.CLAMP));
        plats.clear();
        startY = h - 60 * dp;
        Plat base = plat(w / 2 - 40 * dp, startY, NORMAL);
        base.w = 80 * dp;
        px = w / 2;
        py = startY;
        vx = 0;
        vy = -jump();
        camY = 0;
        topY = startY;
        nextY = startY;
        spawn();
    }

    private float g() { return 1600 * dp; }
    private float jump() { return 780 * dp; }
    private float size() { return 15 * dp; }

    private Plat plat(float x, float y, int type) {
        Plat p = new Plat();
        p.x = x;
        p.y = y;
        p.w = 58 * dp;
        p.type = type;
        if (type == MOVING) p.vx = (rnd.nextBoolean() ? 1 : -1) * (50 + rnd.nextInt(60)) * dp;
        plats.add(p);
        return p;
    }

    private float difficulty() { return Math.min(1, (startY - topY) / (6000 * dp)); }

    private void spawn() {
        float w = getWidth();
        while (nextY > camY - getHeight()) {
            float d = difficulty();
            float gap = (34 + 46 * d + rnd.nextFloat() * (40 + 50 * d)) * dp;
            nextY -= Math.min(gap, 150 * dp);
            float r = rnd.nextFloat();
            int type = r < 0.06f ? SPRING : r < 0.06f + 0.08f + 0.3f * d ? MOVING : NORMAL;
            plat(rnd.nextFloat() * (w - 58 * dp), nextY, type);
            if (rnd.nextFloat() < 0.12f + 0.22f * d) {        // a decoy that crumbles
                plat(rnd.nextFloat() * (w - 58 * dp), nextY + gap * 0.5f, BREAKS);
            }
        }
    }

    @Override protected void step(float dt, boolean over) {
        float w = getWidth(), h = getHeight(), s = size();
        squash = Math.min(1, squash + dt * 3);
        for (Plat p : plats) {
            if (p.type == MOVING) {
                p.x += p.vx * dt;
                if (p.x < 0 || p.x + p.w > w) p.vx = -p.vx;
            }
            if (p.broken) p.fall += dt * 600 * dp;
        }
        if (over) return;

        int dir = hold;
        float target = dir != 0 ? dir * 300 * dp : hasTilt ? Math.max(-320 * dp, Math.min(320 * dp, -tilt * 75 * dp)) : 0;
        vx += (target - vx) * Math.min(1, dt * 10);
        if (Math.abs(vx) > 20 * dp) look = vx > 0 ? 1 : -1;
        px += vx * dt;
        if (px < -s) px = w + s;
        if (px > w + s) px = -s;

        float prev = py;
        vy += g() * dt;
        py += vy * dt;
        if (vy > 0) {
            for (Plat p : plats) {
                if (p.broken) continue;
                if (prev <= p.y && py >= p.y && px > p.x - s * 0.6f && px < p.x + p.w + s * 0.6f) {
                    if (p.type == BREAKS) {
                        p.broken = true;
                        continue;
                    }
                    py = p.y;
                    vy = p.type == SPRING ? -jump() * 1.55f : -jump();
                    squash = 0.7f;
                    break;
                }
            }
        }
        if (py < topY) topY = py;
        score = Math.max(score, (int) ((startY - topY) / (6 * dp)));
        if (py < camY + h * 0.42f) camY = py - h * 0.42f;
        for (int i = plats.size() - 1; i >= 0; i--) if (plats.get(i).y - plats.get(i).fall * 0 > camY + h + 60 * dp || plats.get(i).fall > h) plats.remove(i);
        spawn();
        if (py - s * 2 > camY + h) gameOver(false);
    }

    @Override protected boolean touch(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) hold = e.getX() < getWidth() / 2f ? -1 : 1;
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) hold = 0;
        return true;
    }

    @Override protected void render(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, sky);

        // drifting clouds at a slower depth
        fill.setColor(0xCCFFFFFF);
        for (int i = 0; i < 6; i++) {
            float span = h * 1.6f;
            float cy = ((i * 173 * dp - camY * 0.35f) % span + span) % span - 60 * dp;
            float cx = (i * 97 * dp * 3.1f) % w;
            rr.set(cx - 38 * dp, cy - 12 * dp, cx + 38 * dp, cy + 12 * dp);
            c.drawOval(rr, fill);
            rr.set(cx - 18 * dp, cy - 24 * dp, cx + 22 * dp, cy + 6 * dp);
            c.drawOval(rr, fill);
        }

        for (Plat p : plats) {
            float y = p.y - camY + p.fall;
            if (y < -20 * dp || y > h + 20 * dp) continue;
            int col = p.type == MOVING ? 0xFF4F9BE8 : p.type == BREAKS ? 0xFFB98552 : 0xFF4CC15F;
            if (p.broken) col = (col & 0x00FFFFFF) | 0x88000000;
            roundRect(c, p.x, y + 2 * dp, p.x + p.w, y + 14 * dp, 7 * dp, shade(col, 0.7f));
            roundRect(c, p.x, y, p.x + p.w, y + 12 * dp, 7 * dp, col);
            roundRect(c, p.x + 6 * dp, y + 2 * dp, p.x + p.w - 6 * dp, y + 5 * dp, 2 * dp, shade(col, 1.35f));
            if (p.type == BREAKS) {
                fill.setColor(0xFF7A5230);
                fill.setStrokeWidth(1.5f * dp);
                c.drawLine(p.x + p.w * 0.3f, y, p.x + p.w * 0.4f, y + 12 * dp, fill);
                c.drawLine(p.x + p.w * 0.65f, y, p.x + p.w * 0.58f, y + 12 * dp, fill);
            }
            if (p.type == SPRING) {
                float sx = p.x + p.w / 2;
                fill.setColor(0xFF9AA3B5);
                c.drawRect(sx - 6 * dp, y - 9 * dp, sx + 6 * dp, y, fill);
                roundRect(c, sx - 9 * dp, y - 13 * dp, sx + 9 * dp, y - 8 * dp, 2 * dp, 0xFFE8505B);
            }
        }

        Sprite.blob(c, fill, rr, px, py - camY - size() * squash, size(), squash, look);

        hud(c, 0xFF1C3A5E, 0xFF4F6F95);
        if (score == 0 && !over) {
            text.setTextSize(13 * dp);
            text.setColor(0xFF1C3A5E);
            c.drawText(hasTilt ? "Tilt the phone, or hold a side" : "Hold left or right to steer", w / 2, h * 0.3f, text);
        }
    }
}
