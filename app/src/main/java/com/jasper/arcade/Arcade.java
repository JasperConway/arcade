package com.jasper.arcade;

import android.content.Context;

/** The game list and saved best scores. */
final class Arcade {
    static final String[] IDS = {"blocks", "spring", "snake", "doubles", "glide", "mines", "bricks", "blackjack"};
    static final String[] NAMES = {"Blockpop", "Spring Up", "Snake", "Doubles", "Glide", "Mines", "Bricks", "Blackjack"};
    static final String[] BLURBS = {
            "Fit blocks, clear lines",
            "Bounce up forever",
            "Eat, grow, don't crash",
            "Merge the numbers",
            "Tap to stay aloft",
            "Dodge hidden mines",
            "Smash every brick",
            "Beat the dealer to 21"};
    static final int[] COLORS = {0xFF4F7BE8, 0xFF3FAF6B, 0xFF2E8B57, 0xFFE08A1E, 0xFF9B5DE5, 0xFF5D6B85, 0xFFE8505B, 0xFF1F7A45};

    static int best(Context c, String id) {
        return c.getSharedPreferences("arcade", Context.MODE_PRIVATE).getInt("best_" + id, 0);
    }

    static void saveBest(Context c, String id, int v) {
        c.getSharedPreferences("arcade", Context.MODE_PRIVATE).edit().putInt("best_" + id, v).apply();
    }

    static GameView make(Context c, String id) {
        switch (id) {
            case "blocks": return new BlocksGame(c);
            case "spring": return new SpringGame(c);
            case "snake": return new SnakeGame(c);
            case "doubles": return new DoublesGame(c);
            case "glide": return new GlideGame(c);
            case "mines": return new MinesGame(c);
            case "blackjack": return new BlackjackGame(c);
            default: return new BricksGame(c);
        }
    }

    static String bestText(Context c, String id) {
        int b = best(c, id);
        if (b == 0) return "Not played yet";
        if ("mines".equals(id)) return "Best " + b + "s";
        if ("blackjack".equals(id)) return "Top stack " + String.format(java.util.Locale.UK, "%,d", b);
        return "Best " + b;
    }

    private Arcade() {}
}
