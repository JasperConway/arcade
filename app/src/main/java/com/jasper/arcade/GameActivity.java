package com.jasper.arcade;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;

/** Hosts one game full screen. */
public class GameActivity extends Activity {
    private GameView game;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game = Arcade.make(this, getIntent().getStringExtra("game"));
        setContentView(game);
    }

    @Override protected void onResume() {
        super.onResume();
        game.resume();
    }

    @Override protected void onPause() {
        super.onPause();
        game.pause();
    }
}
