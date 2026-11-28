package com.jasper.arcade;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Single-player blackjack against the dealer. Six-deck shoe, dealer stands on all 17s,
 * blackjack pays 3 to 2, double on any two cards, one split (split aces get one card each).
 * Your chip stack is kept between visits; run out and you start again with 1,000.
 */
final class BlackjackGame extends GameView {
    private static final int BET = 0, PLAY = 1, DEALER = 2, DONE = 3;
    private static final int START = 1000, MIN_CHIP = 10;
    private static final float DEAL_T = 0.28f, FLIP_T = 0.3f;
    private static final int[] CHIPS = {10, 25, 100, 500};
    private static final int[] CHIP_COLORS = {0xFF3B7DD8, 0xFF2E9E57, 0xFF2A2D36, 0xFF8A3FC8};

    private static final class Card {
        final int rank, suit;   // rank 1..13, suit 0 spade 1 heart 2 diamond 3 club
        float t0;               // when it starts flying out of the shoe
        boolean up = true;
        float flipT0 = -1;
        Card(int rank, int suit) { this.rank = rank; this.suit = suit; }
    }

    private static final class Hand {
        final List<Card> cards = new ArrayList<>();
        int bet;
        boolean done, doubled, fromSplit;
        String result;
        int resultColor;
    }

    private static final class Btn {
        final RectF r = new RectF();
        final String id, label;
        final int color;
        boolean on = true;
        Btn(String id, String label, int color) { this.id = id; this.label = label; this.color = color; }
    }

    private final List<Card> shoe = new ArrayList<>();
    private final List<Card> dealer = new ArrayList<>();
    private final List<Hand> hands = new ArrayList<>();
    private final List<Btn> btns = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint felt = new Paint(), sp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rr = new RectF();

    private int state, bank, bet, lastBet = 50, active, peak;
    private float now, nextAt, cw, ch;
    private boolean checkNaturals, dealerDraws, broke = true, loaded;
    private String banner = "";

    BlackjackGame(Context c) { super(c, "blackjack", false); }

    @Override protected String scoreText(int s) { return String.format(Locale.UK, "%,d", s); }
    @Override protected String overTitle() { return "Out of chips"; }
    @Override protected String scoreLabel() { return "BIGGEST STACK"; }

    private SharedPreferences prefs() { return getContext().getSharedPreferences("arcade", Context.MODE_PRIVATE); }

    private void saveBank() { prefs().edit().putInt("bj_bank", bank).apply(); }

    @Override protected void reset() {
        cw = Math.min(54 * dp, getWidth() / 6.2f);
        ch = cw * 1.42f;
        felt.setShader(new RadialGradient(getWidth() / 2f, getHeight() * 0.38f, getHeight() * 0.75f,
                0xFF2F8F57, 0xFF12462A, Shader.TileMode.CLAMP));
        if (!loaded) {
            loaded = true;
            bank = prefs().getInt("bj_bank", START);
            broke = bank < MIN_CHIP;
        }
        if (broke) {
            bank = START;
            broke = false;
            saveBank();
        }
        peak = bank;
        score = bank;
        if (bank > best) {
            best = bank;
            Arcade.saveBest(getContext(), id, best);
        }
        hands.clear();
        dealer.clear();
        banner = "";
        toBet();
    }

    // ---------- shoe ----------

    private Card draw() {
        if (shoe.isEmpty()) shuffle();
        return shoe.remove(shoe.size() - 1);
    }

    private void shuffle() {
        shoe.clear();
        for (int d = 0; d < 6; d++) for (int s = 0; s < 4; s++) for (int r = 1; r <= 13; r++) shoe.add(new Card(r, s));
        Collections.shuffle(shoe, rnd);
    }

    private static int value(Card c) { return c.rank == 1 ? 1 : Math.min(10, c.rank); }

    /** Best total, and whether an ace is counting as 11. */
    private static int total(List<Card> cards, boolean[] soft) {
        int t = 0;
        boolean ace = false;
        for (Card c : cards) {
            if (!c.up) continue;
            t += value(c);
            if (c.rank == 1) ace = true;
        }
        boolean s = ace && t + 10 <= 21;
        if (soft != null) soft[0] = s;
        return s ? t + 10 : t;
    }

    private static int total(List<Card> cards) { return total(cards, null); }

    private boolean natural(Hand h) { return h.cards.size() == 2 && !h.fromSplit && total(h.cards) == 21; }

    private boolean dealerNatural() {
        if (dealer.size() != 2) return false;
        int t = value(dealer.get(0)) + value(dealer.get(1));
        boolean ace = dealer.get(0).rank == 1 || dealer.get(1).rank == 1;
        return ace && t == 11;
    }

    // ---------- flow ----------

    private void toBet() {
        state = BET;
        bet = Math.min(lastBet, bank - bank % MIN_CHIP);
        btns.clear();
        btns.add(new Btn("clear", "Clear", 0xFF5A6478));
        btns.add(new Btn("deal", "Deal", 0xFFE0A21E));
    }

    private void give(List<Card> to, float delay, boolean up) {
        Card c = draw();
        c.up = up;
        c.t0 = now + delay;
        to.add(c);
    }

    private void deal() {
        if (bet < MIN_CHIP || bet > bank) return;
        if (shoe.size() < 78) shuffle();
        bank -= bet;
        lastBet = bet;
        score = bank;
        saveBank();
        hands.clear();
        dealer.clear();
        Hand h = new Hand();
        h.bet = bet;
        hands.add(h);
        active = 0;
        give(h.cards, 0, true);
        give(dealer, 0.18f, true);
        give(h.cards, 0.36f, true);
        give(dealer, 0.54f, false);
        banner = "";
        state = PLAY;
        checkNaturals = true;
        playButtons();
    }

    private void playButtons() {
        btns.clear();
        btns.add(new Btn("hit", "Hit", 0xFF2E9E57));
        btns.add(new Btn("stand", "Stand", 0xFFD9483B));
        btns.add(new Btn("double", "Double", 0xFFE0A21E));
        btns.add(new Btn("split", "Split", 0xFF3B7DD8));
    }

    private void doneButtons() {
        btns.clear();
        btns.add(new Btn("newbet", "Change bet", 0xFF5A6478));
        btns.add(new Btn("rebet", "Deal " + scoreText(Math.min(lastBet, bank - bank % MIN_CHIP)), 0xFFE0A21E));
    }

    private boolean canDouble() {
        Hand h = hands.get(active);
        return state == PLAY && h.cards.size() == 2 && !h.done && bank >= h.bet;
    }

    private boolean canSplit() {
        Hand h = hands.get(active);
        return state == PLAY && hands.size() == 1 && h.cards.size() == 2 && !h.done && bank >= h.bet
                && value(h.cards.get(0)) == value(h.cards.get(1));
    }

    private boolean busy() {
        for (Card c : dealer) if (cardBusy(c)) return true;
        for (Hand h : hands) for (Card c : h.cards) if (cardBusy(c)) return true;
        return false;
    }

    private boolean cardBusy(Card c) {
        return now < c.t0 + DEAL_T || (c.flipT0 >= 0 && now < c.flipT0 + FLIP_T);
    }

    private void act(String id) {
        if (busy()) return;
        Hand h = state == PLAY ? hands.get(active) : null;
        switch (id) {
            case "clear": bet = 0; break;
            case "deal": deal(); break;
            case "hit": if (h != null && !h.done) give(h.cards, 0, true); break;
            case "stand": if (h != null) { h.done = true; advance(); } break;
            case "double":
                if (!canDouble()) break;
                bank -= h.bet;
                score = bank;
                h.bet *= 2;
                h.doubled = true;
                give(h.cards, 0, true);
                break;
            case "split": {
                if (!canSplit()) break;
                bank -= h.bet;
                score = bank;
                Hand b = new Hand();
                b.bet = h.bet;
                b.fromSplit = h.fromSplit = true;
                b.cards.add(h.cards.remove(1));
                hands.add(b);
                give(h.cards, 0, true);
                give(b.cards, 0.2f, true);
                if (h.cards.get(0).rank == 1) h.done = b.done = true;  // split aces: one card each
                break;
            }
            case "newbet": hands.clear(); dealer.clear(); banner = ""; toBet(); break;
            case "rebet":
                hands.clear();
                dealer.clear();
                toBet();
                bet = Math.min(lastBet, bank - bank % MIN_CHIP);
                deal();
                break;
        }
    }

    /** Move to the next unfinished hand, or hand over to the dealer. */
    private void advance() {
        for (int i = 0; i < hands.size(); i++) {
            if (!hands.get(i).done) { active = i; return; }
        }
        state = DEALER;
        nextAt = now + 0.25f;
        dealerDraws = false;
        for (Hand h : hands) if (total(h.cards) <= 21 && !natural(h)) dealerDraws = true;
        btns.clear();
    }

    @Override protected void step(float dt, boolean over) {
        now += dt;
        if (over || busy()) return;
        if (state == PLAY) {
            if (checkNaturals) {
                checkNaturals = false;
                boolean pBJ = natural(hands.get(0)), dBJ = dealerNatural();
                if (pBJ || dBJ) {
                    hands.get(0).done = true;
                    state = DEALER;
                    dealerDraws = false;
                    nextAt = now + 0.2f;
                    btns.clear();
                    return;
                }
            }
            Hand h = hands.get(active);
            int t = total(h.cards);
            if (!h.done && (t >= 21 || (h.doubled && h.cards.size() >= 3))) h.done = true;
            if (h.done) advance();
            return;
        }
        if (state == DEALER && now >= nextAt) {
            Card hole = dealer.get(1);
            if (!hole.up) {
                hole.up = true;
                hole.flipT0 = now;
                nextAt = now + FLIP_T + 0.25f;
                return;
            }
            if (dealerDraws && total(dealer) < 17) {
                give(dealer, 0, true);
                nextAt = now + DEAL_T + 0.3f;
                return;
            }
            settle();
        }
    }

    private void settle() {
        int dt = total(dealer);
        boolean dBJ = dealerNatural(), dBust = dt > 21;
        int net = 0;
        for (Hand h : hands) {
            int pt = total(h.cards);
            if (pt > 21) {
                h.result = "Bust";
                h.resultColor = 0xFFD9483B;
                net -= h.bet;
            } else if (natural(h) && !dBJ) {
                int win = h.bet * 3 / 2;
                bank += h.bet + win;
                net += win;
                h.result = "Blackjack +" + scoreText(win);
                h.resultColor = 0xFFE0A21E;
            } else if (dBJ && !natural(h)) {
                h.result = "Lose";
                h.resultColor = 0xFFD9483B;
                net -= h.bet;
            } else if (dBust || pt > dt) {
                bank += h.bet * 2;
                net += h.bet;
                h.result = "Win +" + scoreText(h.bet);
                h.resultColor = 0xFF2E9E57;
            } else if (pt == dt) {
                bank += h.bet;
                h.result = "Push";
                h.resultColor = 0xFF5A6478;
            } else {
                h.result = "Lose";
                h.resultColor = 0xFFD9483B;
                net -= h.bet;
            }
        }
        banner = dBJ ? "Dealer has blackjack" : dBust ? "Dealer busts" : "Dealer has " + dt;
        if (hands.size() > 1) banner += net > 0 ? "  ·  +" + scoreText(net) : net < 0 ? "  ·  -" + scoreText(-net) : "";
        score = bank;
        saveBank();
        peak = Math.max(peak, bank);
        if (bank > best) {
            best = bank;
            Arcade.saveBest(getContext(), id, best);
        }
        state = DONE;
        if (bank < MIN_CHIP) {
            broke = true;
            score = peak;
            btns.clear();
            postDelayed(new Runnable() {
                @Override public void run() { gameOver(false); }
            }, 1400);
        } else {
            doneButtons();
        }
    }

    // ---------- input ----------

    @Override protected boolean touch(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        for (Btn b : btns) {
            if (b.r.contains(x, y)) {
                if (b.on) act(b.id);
                return true;
            }
        }
        if (state == BET) {
            for (int i = 0; i < CHIPS.length; i++) {
                float cx = chipX(i), cy = chipY(), r = chipR();
                if (Math.hypot(x - cx, y - cy) < r * 1.15f && bet + CHIPS[i] <= bank) {
                    bet += CHIPS[i];
                    return true;
                }
            }
        }
        return true;
    }

    // ---------- layout ----------

    private float chipR() { return Math.min(26 * dp, getWidth() / 11f); }
    private float chipY() { return getHeight() - 40 * dp; }
    private float chipX(int i) { return getWidth() * (i + 0.5f) / CHIPS.length; }
    private float dealerY() { return 104 * dp; }
    private float playerY() { return getHeight() - 92 * dp - 26 * dp - ch; }

    /** Where card i of n sits, left edge, for a hand centred on cx within width span. */
    private float cardX(int i, int n, float cx, float span) {
        float step = n <= 1 ? 0 : Math.min(cw * 0.62f, (span - cw) / (n - 1));
        float wTot = cw + step * (n - 1);
        return cx - wTot / 2 + i * step;
    }

    // ---------- drawing ----------

    @Override protected void render(Canvas c) {
        float w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, felt);

        // table printing
        float arcY = dealerY() + ch + 34 * dp;
        rr.set(-w * 0.15f, arcY - h * 0.35f, w * 1.15f, arcY + 10 * dp);
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeWidth(1.2f * dp);
        sp.setColor(0x40FFFFFF);
        c.drawArc(rr, 20, 140, false, sp);
        sp.setStyle(Paint.Style.FILL);
        text.setTextSize(10 * dp);
        text.setColor(0x66FFFFFF);
        c.drawText("BLACKJACK PAYS 3 TO 2  ·  DEALER STANDS ON 17", w / 2, arcY + 22 * dp, text);

        // chips + best at the top
        text.setColor(0xFFFFFFFF);
        text.setTextSize(28 * dp);
        c.drawText(scoreText(bank), w / 2 + 12 * dp, 42 * dp, text);
        float tw = text.measureText(scoreText(bank));
        chip(c, w / 2 + 12 * dp - tw / 2 - 18 * dp, 32 * dp, 10 * dp, 0xFFE0A21E, null);
        text.setTextSize(11 * dp);
        text.setColor(0xFFA8D8B9);
        c.drawText("CHIPS   ·   TOP STACK " + (best == 0 ? "-" : scoreText(best)), w / 2, 62 * dp, text);

        // dealer
        boolean[] soft = new boolean[1];
        if (!dealer.isEmpty()) {
            int dt = total(dealer, soft);
            label(c, "DEALER", visible(dealer) ? String.valueOf(dt) : "", w / 2, dealerY() - 10 * dp);
            for (int i = 0; i < dealer.size(); i++) card(c, dealer.get(i), cardX(i, dealer.size(), w / 2, w - 40 * dp), dealerY());
        } else if (state == BET) {
            text.setTextSize(11 * dp);
            text.setColor(0x80FFFFFF);
            c.drawText("DEALER", w / 2, dealerY() - 10 * dp, text);
            for (int i = 0; i < 2; i++) {
                float x = i == 0 ? w / 2 - cw - 4 * dp : w / 2 + 4 * dp;
                rr.set(x, dealerY(), x + cw, dealerY() + ch);
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeWidth(1.2f * dp);
                sp.setColor(0x40FFFFFF);
                c.drawRoundRect(rr, 6 * dp, 6 * dp, sp);
                sp.setStyle(Paint.Style.FILL);
            }
        }

        // banner
        if (banner.length() > 0) {
            text.setTextSize(15 * dp);
            float bw = text.measureText(banner) + 28 * dp, by = dealerY() + ch + 24 * dp;
            roundRect(c, w / 2 - bw / 2, by - 15 * dp, w / 2 + bw / 2, by + 9 * dp, 12 * dp, 0x55000000);
            text.setColor(0xFFFFFFFF);
            c.drawText(banner, w / 2, by + 2 * dp, text);
        }

        // player hands
        int n = hands.size();
        for (int k = 0; k < n; k++) {
            Hand hd = hands.get(k);
            float span = n == 1 ? w - 40 * dp : w / 2 - 14 * dp, cx = n == 1 ? w / 2 : w * (k == 0 ? 0.25f : 0.75f);
            float py = playerY();
            if (n > 1 && k == active && state == PLAY) {
                roundRect(c, cx - span / 2 - 4 * dp, py - 8 * dp, cx + span / 2 + 4 * dp, py + ch + 8 * dp, 10 * dp, 0x26FFFFFF);
            }
            for (int i = 0; i < hd.cards.size(); i++) card(c, hd.cards.get(i), cardX(i, hd.cards.size(), cx, span), py);
            int pt = total(hd.cards, soft);
            String tl = visibleAll(hd.cards) ? (soft[0] && pt < 21 && !hd.done ? (pt - 10) + " / " + pt : String.valueOf(pt)) : "";
            label(c, n > 1 ? "HAND " + (k + 1) : "YOU", tl, cx, py + ch + 20 * dp);
            if (hd.doubled) {
                text.setTextSize(10 * dp);
                text.setColor(0xFFE0A21E);
                c.drawText("DOUBLED", cx, py - 8 * dp, text);
            }
            if (hd.result != null) {
                text.setTextSize(14 * dp);
                float rw = text.measureText(hd.result) + 22 * dp, ry = py + ch / 2;
                roundRect(c, cx - rw / 2, ry - 15 * dp, cx + rw / 2, ry + 13 * dp, 14 * dp, hd.resultColor);
                text.setColor(0xFFFFFFFF);
                c.drawText(hd.result, cx, ry + 4 * dp, text);
            }
            // the bet on the table
            stack(c, n == 1 ? w - 34 * dp : cx + span / 2 - 14 * dp, py + ch - 6 * dp, hd.bet, n == 1);
        }

        if (state == BET) drawBetting(c);
        drawButtons(c);
    }

    private boolean visible(List<Card> cs) {
        for (Card c : cs) if (now < c.t0 + DEAL_T) return false;
        return true;
    }

    private boolean visibleAll(List<Card> cs) { return !cs.isEmpty() && visible(cs); }

    private void label(Canvas c, String name, String value, float cx, float y) {
        text.setTextSize(11 * dp);
        String s = value.length() > 0 ? name + "   " : name;
        float nw = text.measureText(s);
        text.setTextSize(15 * dp);
        float vw = text.measureText(value);
        float x = cx - (nw + vw) / 2;
        text.setTextAlign(Paint.Align.LEFT);
        text.setTextSize(11 * dp);
        text.setColor(0xB3FFFFFF);
        c.drawText(s, x, y, text);
        text.setTextSize(15 * dp);
        text.setColor(0xFFFFFFFF);
        c.drawText(value, x + nw, y + 1 * dp, text);
        text.setTextAlign(Paint.Align.CENTER);
    }

    private void drawBetting(Canvas c) {
        float w = getWidth();
        // pending bet in the middle of the table
        float by = playerY() + ch / 2;
        if (bet > 0) {
            stack(c, w / 2, by + 10 * dp, bet, false);
            text.setTextSize(13 * dp);
            text.setColor(0xFFFFFFFF);
            c.drawText("BET " + scoreText(bet), w / 2, by + 44 * dp, text);
        } else {
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(1.5f * dp);
            sp.setColor(0x55FFFFFF);
            c.drawCircle(w / 2, by, 26 * dp, sp);
            sp.setStyle(Paint.Style.FILL);
            text.setTextSize(13 * dp);
            text.setColor(0xB3FFFFFF);
            c.drawText(bank >= MIN_CHIP ? "Tap chips to bet" : "", w / 2, by + 48 * dp, text);
        }
        for (int i = 0; i < CHIPS.length; i++) {
            boolean ok = bet + CHIPS[i] <= bank;
            chip(c, chipX(i), chipY(), chipR(), ok ? CHIP_COLORS[i] : 0xFF55605A, String.valueOf(CHIPS[i]));
        }
        for (Btn b : btns) if (b.id.equals("deal")) b.on = bet >= MIN_CHIP && bet <= bank;
        for (Btn b : btns) if (b.id.equals("clear")) b.on = bet > 0;
    }

    private void drawButtons(Canvas c) {
        if (btns.isEmpty()) return;
        float w = getWidth(), h = getHeight(), m = 12 * dp, gap = 8 * dp, bh = 42 * dp;
        float top = state == BET ? h - 40 * dp - chipR() - 14 * dp - bh : h - bh - 14 * dp;
        if (state == PLAY) {
            for (Btn b : btns) {
                if (b.id.equals("double")) b.on = canDouble();
                else if (b.id.equals("split")) b.on = canSplit();
                else b.on = !hands.get(active).done;
            }
        }
        if (state == BET) {
            // clear on the left, deal on the right, leaving the middle for the bet
            float bw = (w - m * 2) * 0.3f;
            btns.get(0).r.set(m, top, m + bw, top + bh);
            btns.get(1).r.set(w - m - bw, top, w - m, top + bh);
        } else {
            int n = btns.size();
            float bw = (w - m * 2 - gap * (n - 1)) / n;
            for (int i = 0; i < n; i++) btns.get(i).r.set(m + i * (bw + gap), top, m + i * (bw + gap) + bw, top + bh);
        }
        for (Btn b : btns) {
            int col = b.on ? b.color : 0xFF3E4A44;
            roundRect(c, b.r.left, b.r.top + 3 * dp, b.r.right, b.r.bottom + 3 * dp, 12 * dp, shade(col, 0.65f));
            roundRect(c, b.r.left, b.r.top, b.r.right, b.r.bottom, 12 * dp, col);
            roundRect(c, b.r.left + 6 * dp, b.r.top + 3 * dp, b.r.right - 6 * dp, b.r.top + bh * 0.42f, 9 * dp, 0x1FFFFFFF);
            text.setTextSize(15 * dp);
            text.setColor(b.on ? 0xFFFFFFFF : 0x80FFFFFF);
            c.drawText(b.label, b.r.centerX(), b.r.centerY() + 5 * dp, text);
        }
    }

    // ---------- cards ----------

    private void card(Canvas c, Card cd, float tx, float ty) {
        float k = (now - cd.t0) / DEAL_T;
        if (k < 0) return;
        k = Math.min(1, k);
        float e = 1 - (1 - k) * (1 - k) * (1 - k);
        float sx = getWidth() - cw * 0.2f, sy = -ch;
        float x = sx + (tx - sx) * e, y = sy + (ty - sy) * e;

        boolean face = cd.up;
        float scaleX = 1;
        if (cd.flipT0 >= 0 && now < cd.flipT0 + FLIP_T) {
            float f = (now - cd.flipT0) / FLIP_T;
            face = f >= 0.5f;
            scaleX = Math.max(0.04f, Math.abs(1 - 2 * f));
        }
        c.save();
        c.scale(scaleX, 1, x + cw / 2, y + ch / 2);
        float rad = cw * 0.11f;
        roundRect(c, x + 1 * dp, y + 2 * dp, x + cw + 1 * dp, y + ch + 2 * dp, rad, 0x40000000);
        if (!face) {
            roundRect(c, x, y, x + cw, y + ch, rad, 0xFFFFFFFF);
            float in = cw * 0.08f;
            roundRect(c, x + in, y + in, x + cw - in, y + ch - in, rad * 0.6f, 0xFFB8343F);
            c.save();
            c.clipRect(x + in, y + in, x + cw - in, y + ch - in);
            sp.setColor(0x33FFFFFF);
            sp.setStrokeWidth(1.2f * dp);
            float st = cw * 0.16f;
            for (float d = -ch; d < cw + ch; d += st) {
                c.drawLine(x + d, y, x + d + ch, y + ch, sp);
                c.drawLine(x + d, y + ch, x + d + ch, y, sp);
            }
            c.restore();
            sp.setColor(0x66FFFFFF);
            path.reset();
            path.moveTo(x + cw / 2, y + ch / 2 - cw * 0.22f);
            path.lineTo(x + cw / 2 + cw * 0.16f, y + ch / 2);
            path.lineTo(x + cw / 2, y + ch / 2 + cw * 0.22f);
            path.lineTo(x + cw / 2 - cw * 0.16f, y + ch / 2);
            path.close();
            c.drawPath(path, sp);
        } else {
            roundRect(c, x, y, x + cw, y + ch, rad, 0xFFFFFFFF);
            boolean red = cd.suit == 1 || cd.suit == 2;
            int ink = red ? 0xFFD3313D : 0xFF1E2330;
            String rank = cd.rank == 1 ? "A" : cd.rank == 11 ? "J" : cd.rank == 12 ? "Q" : cd.rank == 13 ? "K" : String.valueOf(cd.rank);
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(cw * 0.3f);
            text.setColor(ink);
            c.drawText(rank, x + cw * 0.08f, y + cw * 0.3f, text);
            text.setTextAlign(Paint.Align.CENTER);
            float tw = rank.length() > 1 ? cw * 0.35f : cw * 0.18f;
            suit(c, sp, path, cd.suit, x + cw * 0.08f + tw / 2, y + cw * 0.44f, cw * 0.17f, ink);
            if (cd.rank >= 11) {
                float in = cw * 0.24f;
                roundRect(c, x + in, y + ch * 0.26f, x + cw - cw * 0.1f, y + ch - cw * 0.1f, rad * 0.5f, red ? 0xFFFCE6E8 : 0xFFE7EAF2);
                text.setTextSize(cw * 0.42f);
                text.setColor(ink);
                float fx = x + (in + cw - cw * 0.1f) / 2;
                c.drawText(rank, fx, y + ch * 0.62f, text);
                suit(c, sp, path, cd.suit, fx, y + ch * 0.8f, cw * 0.2f, ink);
            } else {
                suit(c, sp, path, cd.suit, x + cw * 0.58f, y + ch * 0.62f, cd.rank == 1 ? cw * 0.5f : cw * 0.4f, ink);
            }
        }
        c.restore();
    }

    /** Suits drawn as shapes. 0 spade, 1 heart, 2 diamond, 3 club. */
    static void suit(Canvas c, Paint sp, Path path, int s, float x, float y, float size, int color) {
        sp.setColor(color);
        sp.setStyle(Paint.Style.FILL);
        path.reset();
        switch (s) {
            case 1:
                c.drawCircle(x - size * 0.24f, y - size * 0.14f, size * 0.27f, sp);
                c.drawCircle(x + size * 0.24f, y - size * 0.14f, size * 0.27f, sp);
                path.moveTo(x - size * 0.5f, y - size * 0.06f);
                path.lineTo(x + size * 0.5f, y - size * 0.06f);
                path.lineTo(x, y + size * 0.5f);
                path.close();
                c.drawPath(path, sp);
                break;
            case 2:
                path.moveTo(x, y - size * 0.5f);
                path.lineTo(x + size * 0.38f, y);
                path.lineTo(x, y + size * 0.5f);
                path.lineTo(x - size * 0.38f, y);
                path.close();
                c.drawPath(path, sp);
                break;
            case 0:
                c.drawCircle(x - size * 0.24f, y + size * 0.08f, size * 0.25f, sp);
                c.drawCircle(x + size * 0.24f, y + size * 0.08f, size * 0.25f, sp);
                path.moveTo(x - size * 0.48f, y + size * 0.02f);
                path.lineTo(x + size * 0.48f, y + size * 0.02f);
                path.lineTo(x, y - size * 0.5f);
                path.close();
                stem(path, x, y, size);
                c.drawPath(path, sp);
                break;
            default:
                c.drawCircle(x, y - size * 0.2f, size * 0.22f, sp);
                c.drawCircle(x - size * 0.24f, y + size * 0.1f, size * 0.22f, sp);
                c.drawCircle(x + size * 0.24f, y + size * 0.1f, size * 0.22f, sp);
                c.drawCircle(x, y + size * 0.02f, size * 0.12f, sp);
                stem(path, x, y, size);
                c.drawPath(path, sp);
        }
    }

    private static void stem(Path path, float x, float y, float size) {
        path.moveTo(x, y + size * 0.05f);
        path.lineTo(x + size * 0.17f, y + size * 0.5f);
        path.lineTo(x - size * 0.17f, y + size * 0.5f);
        path.close();
    }

    // ---------- chips ----------

    private void chip(Canvas c, float x, float y, float r, int color, String label) {
        sp.setStyle(Paint.Style.FILL);
        sp.setColor(0x55000000);
        c.drawCircle(x, y + r * 0.12f, r, sp);
        sp.setColor(color);
        c.drawCircle(x, y, r, sp);
        // edge stripes
        sp.setColor(0xEEFFFFFF);
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            float cx = x + (float) Math.cos(a) * r * 0.83f, cy = y + (float) Math.sin(a) * r * 0.83f;
            c.save();
            c.rotate((float) Math.toDegrees(a), cx, cy);
            rr.set(cx - r * 0.13f, cy - r * 0.2f, cx + r * 0.13f, cy + r * 0.2f);
            c.drawRoundRect(rr, r * 0.05f, r * 0.05f, sp);
            c.restore();
        }
        sp.setColor(shade(color, 1.25f));
        c.drawCircle(x, y, r * 0.62f, sp);
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeWidth(Math.max(1, r * 0.06f));
        sp.setColor(0x99FFFFFF);
        c.drawCircle(x, y, r * 0.62f, sp);
        sp.setStyle(Paint.Style.FILL);
        if (label != null) {
            text.setTextSize(r * (label.length() >= 3 ? 0.5f : 0.6f));
            text.setColor(0xFFFFFFFF);
            c.drawText(label, x, y + r * 0.2f, text);
        }
    }

    /** The bet as a little pile of chips, biggest at the bottom. */
    private void stack(Canvas c, float x, float y, int amount, boolean small) {
        if (amount <= 0) return;
        float r = small ? 12 * dp : 18 * dp;
        List<Integer> cols = new ArrayList<>();
        int left = amount;
        for (int i = CHIPS.length - 1; i >= 0 && cols.size() < 10; i--) {
            while (left >= CHIPS[i] && cols.size() < 10) {
                cols.add(CHIP_COLORS[i]);
                left -= CHIPS[i];
            }
        }
        for (int i = 0; i < cols.size(); i++) {
            float cy = y - i * r * 0.22f;
            sp.setColor(shade(cols.get(i), 0.6f));
            c.drawCircle(x, cy + r * 0.12f, r, sp);
            sp.setColor(cols.get(i));
            c.drawCircle(x, cy, r, sp);
        }
        float top = y - (cols.size() - 1) * r * 0.22f;
        chip(c, x, top, r, cols.get(cols.size() - 1), null);
        if (small) {
            text.setTextSize(10 * dp);
            text.setColor(0xFFFFFFFF);
            c.drawText(scoreText(amount), x, y + r + 12 * dp, text);
        }
    }
}
