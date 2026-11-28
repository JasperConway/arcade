package com.jasper.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * Base for every game: a 60 fps frame loop (Choreographer), best-score keeping
 * and the shared "game over" card. Subclasses implement step / render / touch.
 */
abstract class GameView extends View implements Choreographer.FrameCallback {
    final String id;
    final float dp;
    final boolean lowerIsBetter;    // e.g. Mines: fastest time wins
    protected int score, best;
    protected boolean over, won, newBest;
    private long overAt;
    private boolean running;
    private long lastNs;

    protected final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    GameView(Context c, String id, boolean lowerIsBetter) {
        super(c);
        this.id = id;
        this.lowerIsBetter = lowerIsBetter;
        dp = c.getResources().getDisplayMetrics().density;
        best = Arcade.best(c, id);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
    }

    // ---------- loop ----------

    void resume() {
        if (running) return;
        running = true;
        lastNs = 0;
        Choreographer.getInstance().postFrameCallback(this);
        onResumeGame();
    }

    void pause() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        onPauseGame();
    }

    @Override public void doFrame(long ns) {
        if (!running) return;
        float dt = lastNs == 0 ? 0 : (ns - lastNs) / 1e9f;
        lastNs = ns;
        if (dt > 0.05f) dt = 0.05f;          // after a stall, don't teleport
        if (getWidth() > 0) {
            if (!ready) { ready = true; reset(); }
            step(dt, over);
        }
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    private boolean ready;

    protected void onResumeGame() {}
    protected void onPauseGame() {}

    /** Start or restart a round. Width/height are known by now. */
    protected abstract void reset();

    /** Advance by dt seconds. Animations may continue while over. */
    protected abstract void step(float dt, boolean over);

    protected abstract void render(Canvas c);

    protected abstract boolean touch(MotionEvent e);

    @Override protected final void onDraw(Canvas c) {
        if (!ready) return;
        render(c);
        if (over) drawOver(c);
    }

    @Override public final boolean onTouchEvent(MotionEvent e) {
        if (!ready) return true;
        if (over) {
            if (e.getAction() == MotionEvent.ACTION_UP && System.currentTimeMillis() - overAt > 600) {
                over = won = newBest = false;
                score = 0;
                reset();
            }
            return true;
        }
        return touch(e);
    }

    // ---------- ending ----------

    protected void gameOver(boolean didWin) {
        if (over) return;
        over = true;
        won = didWin;
        overAt = System.currentTimeMillis();
        boolean counts = lowerIsBetter ? didWin : score > 0;
        if (counts && (best == 0 || (lowerIsBetter ? score < best : score > best))) {
            best = score;
            newBest = true;
            Arcade.saveBest(getContext(), id, best);
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
    }

    protected String scoreText(int s) { return String.valueOf(s); }
    protected String overTitle() { return won ? "You did it!" : "Game over"; }
    protected String scoreLabel() { return lowerIsBetter ? "TIME" : "SCORE"; }

    private void drawOver(Canvas c) {
        fill.setColor(0x99000000);
        c.drawRect(0, 0, getWidth(), getHeight(), fill);
        float w = Math.min(getWidth() - 40 * dp, 260 * dp), h = 190 * dp;
        float x = (getWidth() - w) / 2, y = (getHeight() - h) / 2;
        r.set(x, y, x + w, y + h);
        fill.setColor(0xFFFFFFFF);
        c.drawRoundRect(r, 18 * dp, 18 * dp, fill);
        float cx = getWidth() / 2f;
        text.setColor(0xFF222838);
        text.setTextSize(24 * dp);
        c.drawText(overTitle(), cx, y + 42 * dp, text);
        text.setColor(0xFF8A90A0);
        text.setTextSize(13 * dp);
        c.drawText(scoreLabel(), cx, y + 74 * dp, text);
        text.setColor(0xFF222838);
        text.setTextSize(34 * dp);
        c.drawText(scoreText(score), cx, y + 110 * dp, text);
        text.setTextSize(14 * dp);
        text.setColor(newBest ? 0xFFE08A1E : 0xFF8A90A0);
        c.drawText(newBest ? "New best!" : "Best  " + (best == 0 ? "-" : scoreText(best)), cx, y + 136 * dp, text);
        if (System.currentTimeMillis() - overAt > 600) {
            text.setColor(0xFF6C4BE0);
            text.setTextSize(15 * dp);
            c.drawText("Tap to play again", cx, y + 170 * dp, text);
        }
    }

    // ---------- helpers ----------

    /** Score / best header used by most games. */
    protected void hud(Canvas c, int textColor, int subColor) {
        text.setColor(textColor);
        text.setTextSize(30 * dp);
        c.drawText(scoreText(score), getWidth() / 2f, 44 * dp, text);
        text.setColor(subColor);
        text.setTextSize(12 * dp);
        c.drawText("BEST " + (best == 0 ? "-" : scoreText(best)), getWidth() / 2f, 62 * dp, text);
    }

    protected void roundRect(Canvas c, float l, float t, float rr, float b, float radius, int color) {
        r.set(l, t, rr, b);
        fill.setColor(color);
        c.drawRoundRect(r, radius, radius, fill);
    }

    static int shade(int color, float f) {
        int a = color >>> 24, red = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        if (f > 1) {
            red = (int) (red + (255 - red) * (f - 1));
            g = (int) (g + (255 - g) * (f - 1));
            b = (int) (b + (255 - b) * (f - 1));
        } else {
            red = (int) (red * f);
            g = (int) (g * f);
            b = (int) (b * f);
        }
        return (a << 24) | (Math.min(255, red) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    /** A glossy rounded block: base colour with a light top and dark bottom edge. */
    protected void block(Canvas c, float l, float t, float size, int color) {
        float rad = size * 0.18f, e = Math.max(1, size * 0.1f);
        roundRect(c, l, t, l + size, t + size, rad, shade(color, 0.72f));
        roundRect(c, l, t, l + size, t + size - e, rad, shade(color, 1.35f));
        roundRect(c, l + e * 0.6f, t + e, l + size - e * 0.6f, t + size - e, rad * 0.8f, color);
    }
}
