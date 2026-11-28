package com.jasper.arcade;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The game picker: a two-column grid of cards. */
public class MenuActivity extends Activity {
    private final TextView[] bests = new TextView[Arcade.IDS.length];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(16), dp(12), dp(16));
        scroll.addView(root);

        TextView title = text("Arcade", 28, 0xFFFFFFFF, true);
        title.setPadding(dp(4), 0, 0, 0);
        root.addView(title);
        TextView sub = text("Pick a game", 14, 0xFF8C96B0, false);
        sub.setPadding(dp(4), 0, 0, dp(10));
        root.addView(sub);

        LinearLayout row = null;
        for (int i = 0; i < Arcade.IDS.length; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                root.addView(row);
            }
            row.addView(card(i));
        }
        if (Arcade.IDS.length % 2 == 1) {
            View pad = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, 1, 1);
            lp.leftMargin = lp.rightMargin = dp(5);
            row.addView(pad, lp);
        }
        TextView upd = text("Check for updates  \u00B7  version " + Updater.currentName(this), 13, 0xFF8C96B0, false);
        upd.setGravity(android.view.Gravity.CENTER);
        upd.setPadding(0, dp(14), 0, dp(14));
        upd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Updater.checkNow(MenuActivity.this); }
        });
        root.addView(upd, new LinearLayout.LayoutParams(-1, -2));
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        for (int i = 0; i < bests.length; i++) bests[i].setText(Arcade.bestText(this, Arcade.IDS[i]));
        Updater.checkSoon(this);
    }

    private View card(final int i) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, round(0xFF2A3550, 14));
        bg.addState(new int[]{}, round(0xFF202A42, 14));
        c.setBackground(bg);

        IconView icon = new IconView(this, Arcade.IDS[i], Arcade.COLORS[i]);
        c.addView(icon, new LinearLayout.LayoutParams(-1, dp(84)));
        TextView name = text(Arcade.NAMES[i], 16, 0xFFFFFFFF, true);
        name.setPadding(0, dp(8), 0, 0);
        c.addView(name);
        TextView blurb = text(Arcade.BLURBS[i], 12, 0xFF8C96B0, false);
        blurb.setSingleLine(true);
        c.addView(blurb);
        bests[i] = text("", 12, 0xFFF7CF46, true);
        bests[i].setPadding(0, dp(4), 0, 0);
        c.addView(bests[i]);

        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent in = new Intent(MenuActivity.this, GameActivity.class);
                in.putExtra("game", Arcade.IDS[i]);
                startActivity(in);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = lp.rightMargin = dp(5);
        lp.bottomMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** Each game's picture, drawn with shapes. */
    static final class IconView extends View {
        private final String id;
        private final int color;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        IconView(Context c, String id, int color) {
            super(c);
            this.id = id;
            this.color = color;
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        private final Path path = new Path();
        private final Paint bgp = new Paint(Paint.ANTI_ALIAS_FLAG);

        private static int[] grad(String id) {
            switch (id) {
                case "blocks": return new int[]{0xFF9ED8F4, 0xFF5BA9DE};
                case "spring": return new int[]{0xFF6CC6F2, 0xFFC8ECFF};
                case "snake": return new int[]{0xFF46A866, 0xFF22693B};
                case "doubles": return new int[]{0xFFFFB55A, 0xFFE0721C};
                case "glide": return new int[]{0xFF2E1F66, 0xFFE58A63};
                case "mines": return new int[]{0xFF75849F, 0xFF3C4763};
                case "blackjack": return new int[]{0xFF35A062, 0xFF145C33};
                default: return new int[]{0xFF2C3860, 0xFF141A2C};
            }
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            int[] g = grad(id);
            bgp.setShader(new android.graphics.LinearGradient(0, 0, 0, h, g[0], g[1], android.graphics.Shader.TileMode.CLAMP));
        }

        private void rr(Canvas c, float l, float t, float rt, float b, float rad, int color) {
            Sprite.rr(c, p, r, l, t, rt, b, rad, color);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            r.set(0, 0, w, h);
            c.drawRoundRect(r, 10 * d, 10 * d, bgp);
            c.save();
            path.reset();
            path.addRoundRect(new RectF(0, 0, w, h), 10 * d, 10 * d, Path.Direction.CW);
            c.clipPath(path);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            float cx = w / 2, cy = h / 2, u = h / 10;
            switch (id) {
                case "blocks": {
                    Sprite.flake(c, p, w * 0.1f, h * 0.2f, u * 1.6f, 0x55FFFFFF);
                    Sprite.flake(c, p, w * 0.9f, h * 0.82f, u * 2f, 0x44FFFFFF);
                    float s = u * 1.55f, bl = cx - s * 2.5f - u * 0.4f, bt = cy - s * 2 - u * 0.4f;
                    rr(c, bl, bt, bl + s * 5 + u * 0.8f, bt + s * 4 + u * 0.8f, u * 0.6f, 0xFF182756);
                    for (int i = 0; i < 4; i++) for (int j = 0; j < 5; j++)
                        rr(c, bl + u * 0.4f + j * s + 1, bt + u * 0.4f + i * s + 1, bl + u * 0.4f + (j + 1) * s - 1, bt + u * 0.4f + (i + 1) * s - 1, s * 0.12f, 0xFF203470);
                    int[][] on = {{1, 0}, {2, 0}, {3, 0}, {3, 1}, {3, 2}, {2, 2}, {3, 3}, {3, 4}, {2, 4}, {1, 4}, {0, 4}};
                    for (int[] o : on) Sprite.ice(c, p, r, path2, bl + u * 0.4f + o[1] * s + 0.5f, bt + u * 0.4f + o[0] * s + 0.5f, s - 1, 0, false);
                    p.setColor(0xCCFFFFFF);
                    for (int i = 0; i < 9; i++) c.drawCircle((i * 37 % 100) / 100f * w, (i * 53 % 100) / 100f * h, d * (i % 2 == 0 ? 1.6f : 1f), p);
                    break;
                }
                case "spring": {
                    cloud(c, w * 0.2f, h * 0.25f, u * 1.2f);
                    cloud(c, w * 0.85f, h * 0.45f, u * 0.9f);
                    rr(c, cx - u * 6, h - u * 1.4f, cx - u * 1.6f, h - u * 0.5f, u * 0.4f, 0xFF3FAF5E);
                    rr(c, cx - u * 6, h - u * 1.4f, cx - u * 1.6f, h - u * 1.05f, u * 0.4f, 0xFF7FE08F);
                    rr(c, cx + u * 1.2f, cy + u * 1.6f, cx + u * 5.6f, cy + u * 2.5f, u * 0.4f, 0xFF3FAF5E);
                    rr(c, cx + u * 1.2f, cy + u * 1.6f, cx + u * 5.6f, cy + u * 1.95f, u * 0.4f, 0xFF7FE08F);
                    // spring on the right platform
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(u * 0.3f);
                    p.setColor(0xFF8A94A8);
                    path.reset();
                    float sx = cx + u * 3.4f, sb = cy + u * 1.6f;
                    path.moveTo(sx - u * 0.6f, sb);
                    for (int i = 1; i <= 4; i++) path.lineTo(sx + (i % 2 == 0 ? -u * 0.6f : u * 0.6f), sb - i * u * 0.35f);
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL);
                    rr(c, sx - u * 0.9f, sb - u * 1.8f, sx + u * 0.9f, sb - u * 1.35f, u * 0.2f, 0xFFE8505B);
                    // motion lines + hero mid-jump
                    p.setColor(0x99FFFFFF);
                    p.setStrokeWidth(u * 0.25f);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    c.drawLine(cx - u * 1.6f, cy + u * 1.4f, cx - u * 1.6f, cy + u * 3, p);
                    c.drawLine(cx + u * 0.2f, cy + u * 1.8f, cx + u * 0.2f, cy + u * 3.4f, p);
                    Sprite.blob(c, p, r, cx - u * 0.7f, cy - u * 0.6f, u * 1.8f, 1f, 0.6f);
                    break;
                }
                case "snake": {
                    float s = u * 1.6f;
                    p.setColor(0x16FFFFFF);
                    for (int i = 0; i * s < h; i++) for (int j = 0; j * s < w; j++) if ((i + j) % 2 == 0) c.drawRect(j * s, i * s, (j + 1) * s, (i + 1) * s, p);
                    int[][] seg = {{-4, 1}, {-3, 1}, {-2, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {2, -1}};
                    float ox = cx - s * 0.2f, oy = cy;
                    for (int i = 0; i < seg.length; i++) {
                        int col = Sprite.mix(0xFF3F9B4A, 0xFFA5E866, (float) i / (seg.length - 1));
                        float x = ox + seg[i][0] * s, y = oy + seg[i][1] * s, in = s * 0.06f;
                        rr(c, x - s / 2 + in, y - s / 2 + in, x + s / 2 - in, y + s / 2 - in, s * 0.32f, col);
                    }
                    float hx = ox + 2 * s, hy = oy - s;
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(hx + s * 0.12f, hy - s * 0.2f, s * 0.16f, p);
                    c.drawCircle(hx + s * 0.12f, hy + s * 0.2f, s * 0.16f, p);
                    p.setColor(0xFF10251A);
                    c.drawCircle(hx + s * 0.18f, hy - s * 0.2f, s * 0.08f, p);
                    c.drawCircle(hx + s * 0.18f, hy + s * 0.2f, s * 0.08f, p);
                    float ax = ox + 3.6f * s, ay = oy + s * 0.6f;
                    p.setColor(0xFFE8505B);
                    c.drawCircle(ax, ay, s * 0.5f, p);
                    p.setColor(0x66FFFFFF);
                    c.drawCircle(ax - s * 0.17f, ay - s * 0.14f, s * 0.13f, p);
                    rr(c, ax + s * 0.02f, ay - s * 0.72f, ax + s * 0.36f, ay - s * 0.48f, s * 0.1f, 0xFF7FE08F);
                    break;
                }
                case "doubles": {
                    int[] bgc = {0xFFF2F4FF, 0xFFFFC27A, 0xFFFF7E5F, 0xFF9B5DE5};
                    String[] lab = {"2", "8", "32", "2048"};
                    float s = u * 3.5f, g = u * 0.35f, l = cx - s - g / 2, t = cy - s - g / 2;
                    rr(c, l - g, t - g, l + s * 2 + g * 2, t + s * 2 + g * 2, u * 0.8f, 0x33000000);
                    for (int i = 0; i < 4; i++) {
                        float x = l + (i % 2) * (s + g), y = t + (i / 2) * (s + g);
                        rr(c, x, y + u * 0.25f, x + s, y + s + u * 0.25f, u * 0.6f, GameView.shade(bgc[i], 0.75f));
                        rr(c, x, y, x + s, y + s, u * 0.6f, bgc[i]);
                        p.setTextSize(lab[i].length() >= 4 ? s * 0.3f : lab[i].length() == 2 ? s * 0.42f : s * 0.5f);
                        p.setColor(i == 0 ? 0xFF3A4366 : 0xFFFFFFFF);
                        c.drawText(lab[i], x + s / 2, y + s / 2 + p.getTextSize() * 0.36f, p);
                    }
                    break;
                }
                case "glide": {
                    p.setColor(0xAAFFFFFF);
                    for (int i = 0; i < 12; i++) c.drawCircle((i * 41 % 100) / 100f * w, (i * 29 % 60) / 100f * h, d * (i % 3 == 0 ? 1.4f : 0.9f), p);
                    float tw = u * 2.6f, tx = w * 0.68f;
                    tower(c, tx, 0, cy - u * 1.9f, tw, true);
                    tower(c, tx, cy + u * 2.1f, h, tw, false);
                    p.setColor(0x55FFFFFF);
                    for (int i = 0; i < 4; i++) c.drawCircle(cx - u * 2.2f - i * u * 1.1f, cy + u * 0.9f + i * u * 0.35f, u * 0.22f, p);
                    c.save();
                    c.rotate(-12, cx - u * 0.6f, cy);
                    plane(c, cx - u * 0.6f, cy, u * 2.1f, p);
                    c.restore();
                    break;
                }
                case "mines": {
                    float s = u * 2.4f, l = cx - s * 2.5f, t = cy - s * 1.5f, g = u * 0.15f;
                    String[] grid = {"#", "1", " ", "1", "#",
                                     "F", "2", "1", "2", "#",
                                     "#", "M", "1", "#", "#"};
                    for (int i = 0; i < 15; i++) {
                        float x = l + (i % 5) * s, y = t + (i / 5) * s;
                        String v = grid[i];
                        if (v.equals("#") || v.equals("F")) {
                            rr(c, x + g, y + g, x + s - g, y + s - g, s * 0.14f, 0xFF4B5876);
                            rr(c, x + g, y + g, x + s - g, y + s - g * 3, s * 0.14f, 0xFF8796B5);
                            if (v.equals("F")) {
                                p.setColor(0xFFE4E9F2);
                                c.drawRect(x + s * 0.42f, y + s * 0.2f, x + s * 0.5f, y + s * 0.78f, p);
                                path.reset();
                                path.moveTo(x + s * 0.5f, y + s * 0.18f);
                                path.lineTo(x + s * 0.82f, y + s * 0.34f);
                                path.lineTo(x + s * 0.5f, y + s * 0.5f);
                                path.close();
                                p.setColor(0xFFE8505B);
                                c.drawPath(path, p);
                            }
                        } else {
                            rr(c, x + g, y + g, x + s - g, y + s - g, s * 0.14f, v.equals("M") ? 0xFFE8505B : 0xFFE4E9F2);
                            if (v.equals("M")) {
                                p.setColor(0xFF1C2230);
                                p.setStrokeWidth(s * 0.09f);
                                for (int a = 0; a < 4; a++) {
                                    double tt = Math.PI / 4 * a;
                                    float dx = (float) Math.cos(tt) * s * 0.32f, dy = (float) Math.sin(tt) * s * 0.32f;
                                    c.drawLine(x + s / 2 - dx, y + s / 2 - dy, x + s / 2 + dx, y + s / 2 + dy, p);
                                }
                                c.drawCircle(x + s / 2, y + s / 2, s * 0.22f, p);
                                p.setColor(0xCCFFFFFF);
                                c.drawCircle(x + s * 0.43f, y + s * 0.43f, s * 0.06f, p);
                            } else if (!v.equals(" ")) {
                                p.setTextSize(s * 0.6f);
                                p.setColor(v.equals("1") ? 0xFF3B7DD8 : 0xFF2E9E57);
                                c.drawText(v, x + s / 2, y + s * 0.72f, p);
                            }
                        }
                    }
                    break;
                }
                case "blackjack": {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(d);
                    p.setColor(0x40FFFFFF);
                    r.set(-w * 0.2f, -h * 0.6f, w * 1.2f, h * 0.92f);
                    c.drawArc(r, 20, 140, false, p);
                    p.setStyle(Paint.Style.FILL);
                    float cw = u * 4.2f, chh = cw * 1.42f;
                    bjCard(c, cx - u * 2.4f, cy + u * 0.3f, cw, chh, -12, "A", 0);
                    bjCard(c, cx + u * 0.6f, cy + u * 0.1f, cw, chh, 9, "K", 1);
                    int[] chipCols = {0xFF8A3FC8, 0xFF2A2D36, 0xFF2E9E57};
                    for (int i = 0; i < 3; i++) bjChip(c, w - u * 2.6f, h - u * 1.6f - i * u * 0.55f, u * 1.3f, chipCols[i]);
                    bjChip(c, u * 2.4f, h - u * 1.6f, u * 1.3f, 0xFF3B7DD8);
                    break;
                }
                default: {
                    int[] cols = {0xFFE8505B, 0xFFF59E42, 0xFFF7CF46, 0xFF5CC96B, 0xFF3FC1D9};
                    float bw = (w - u * 1.6f) / 6, bh = u * 0.95f;
                    for (int row = 0; row < 5; row++) for (int col = 0; col < 6; col++) {
                        if (row == 4 && (col == 2 || col == 3)) continue;
                        if (row == 3 && col == 3) continue;
                        float x = u * 0.8f + col * bw, y = u * 0.7f + row * (bh + u * 0.2f);
                        rr(c, x + 1, y, x + bw - 1, y + bh, u * 0.25f, GameView.shade(cols[row], 0.72f));
                        rr(c, x + 1, y, x + bw - 1, y + bh * 0.8f, u * 0.25f, cols[row]);
                        rr(c, x + u * 0.4f, y + u * 0.12f, x + bw - u * 0.4f, y + u * 0.3f, u * 0.1f, 0x66FFFFFF);
                    }
                    p.setColor(0x33FFFFFF);
                    c.drawCircle(cx - u * 1.4f, cy + u * 2.9f, u * 0.45f, p);
                    p.setColor(0x66FFFFFF);
                    c.drawCircle(cx - u * 0.6f, cy + u * 2.1f, u * 0.55f, p);
                    p.setColor(0xFFFFFFFF);
                    c.drawCircle(cx + u * 0.3f, cy + u * 1.3f, u * 0.65f, p);
                    rr(c, cx - u * 3, h - u * 1.5f, cx + u * 3, h - u * 0.7f, u * 0.4f, 0xFFDDE3F5);
                    rr(c, cx - u * 2.6f, h - u * 1.35f, cx + u * 2.6f, h - u * 1.15f, u * 0.1f, 0xFFFFFFFF);
                }
            }
            // soft gloss across the top
            rr(c, 0, 0, w, h * 0.45f, 0, 0x14FFFFFF);
            c.restore();
        }

        private final Path path2 = new Path();

        private void bjCard(Canvas c, float cx, float cy, float cw, float chh, float angle, String rank, int suit) {
            c.save();
            c.rotate(angle, cx, cy);
            float l = cx - cw / 2, t = cy - chh / 2, rad = cw * 0.12f;
            rr(c, l + cw * 0.04f, t + cw * 0.06f, l + cw * 1.04f, t + chh + cw * 0.06f, rad, 0x55000000);
            rr(c, l, t, l + cw, t + chh, rad, 0xFFFFFFFF);
            int ink = suit == 1 || suit == 2 ? 0xFFD3313D : 0xFF1E2330;
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(cw * 0.32f);
            p.setColor(ink);
            c.drawText(rank, l + cw * 0.09f, t + cw * 0.33f, p);
            p.setTextAlign(Paint.Align.CENTER);
            if (rank.equals("K")) {
                rr(c, l + cw * 0.26f, t + chh * 0.26f, l + cw * 0.9f, t + chh - cw * 0.1f, rad * 0.5f, 0xFFFCE6E8);
                p.setTextSize(cw * 0.42f);
                p.setColor(ink);
                c.drawText(rank, l + cw * 0.58f, t + chh * 0.62f, p);
                BlackjackGame.suit(c, p, path2, suit, l + cw * 0.58f, t + chh * 0.8f, cw * 0.2f, ink);
            } else {
                BlackjackGame.suit(c, p, path2, suit, l + cw * 0.55f, t + chh * 0.6f, cw * 0.5f, ink);
            }
            c.restore();
        }

        private void bjChip(Canvas c, float x, float y, float r, int color) {
            p.setColor(GameView.shade(color, 0.6f));
            c.drawCircle(x, y + r * 0.2f, r, p);
            p.setColor(color);
            c.drawCircle(x, y, r, p);
            p.setColor(0xEEFFFFFF);
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i;
                c.drawCircle(x + (float) Math.cos(a) * r * 0.8f, y + (float) Math.sin(a) * r * 0.8f, r * 0.13f, p);
            }
            p.setColor(GameView.shade(color, 1.3f));
            c.drawCircle(x, y, r * 0.55f, p);
        }

        private void cloud(Canvas c, float x, float y, float s) {
            p.setColor(0xEEFFFFFF);
            c.drawCircle(x, y, s, p);
            c.drawCircle(x - s * 1.1f, y + s * 0.35f, s * 0.7f, p);
            c.drawCircle(x + s * 1.1f, y + s * 0.3f, s * 0.75f, p);
            rr(c, x - s * 1.8f, y + s * 0.2f, x + s * 1.8f, y + s * 1.05f, s * 0.4f, 0xEEFFFFFF);
        }

        private void tower(Canvas c, float x, float top, float bottom, float tw, boolean hanging) {
            float u = getHeight() / 10f;
            p.setColor(0xFF2E1F57);
            c.drawRect(x, top, x + tw, bottom, p);
            p.setColor(0xFF3E2C72);
            c.drawRect(x, top, x + tw * 0.12f, bottom, p);
            float capY = hanging ? bottom - u * 0.7f : top;
            rr(c, x - u * 0.25f, capY, x + tw + u * 0.25f, capY + u * 0.7f, u * 0.15f, 0xFF54409A);
            int k = 0;
            for (float wy = hanging ? bottom - u * 1.5f : top + u * 1.1f; hanging ? wy > top : wy < bottom - u * 0.4f; wy += hanging ? -u * 0.8f : u * 0.8f) {
                for (int col = 0; col < 3; col++, k++) {
                    p.setColor((k * 7 % 5) < 2 ? 0xFFFFD27A : 0xFF443276);
                    float wx = x + tw * 0.22f + col * tw * 0.24f;
                    c.drawRect(wx, wy, wx + tw * 0.14f, wy + u * 0.4f, p);
                }
            }
        }

        private void sq(Canvas c, float x, float y, float s, int col) {
            r.set(x, y, x + s, y + s);
            p.setColor(GameView.shade(col, 0.75f));
            c.drawRoundRect(r, s * 0.18f, s * 0.18f, p);
            r.set(x, y, x + s, y + s * 0.9f);
            p.setColor(col);
            c.drawRoundRect(r, s * 0.18f, s * 0.18f, p);
        }

        private void blob(Canvas c, float x, float y, float s) {
            Sprite.blob(c, p, r, x, y, s, 1, 0);
        }

        static void plane(Canvas c, float x, float y, float s, Paint p) {
            Path pl = new Path();
            pl.moveTo(x + s * 1.3f, y);
            pl.lineTo(x - s, y - s * 0.75f);
            pl.lineTo(x - s * 0.45f, y);
            pl.lineTo(x - s, y + s * 0.75f);
            pl.close();
            p.setColor(0xFFFFFFFF);
            c.drawPath(pl, p);
            Path fold = new Path();
            fold.moveTo(x + s * 1.3f, y);
            fold.lineTo(x - s * 0.45f, y);
            fold.lineTo(x - s * 0.7f, y + s * 0.5f);
            fold.close();
            p.setColor(0xFFD8D2F0);
            c.drawPath(fold, p);
        }
    }
}
