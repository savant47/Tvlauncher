package com.asser.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;

/**
 * Ultra-lightweight direct video stream player (.mp4 / .m3u8) with zero ExoPlayer bloat.
 */
public final class CastPlayerActivity extends Activity {
    private VideoView videoView;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER);
        root.addView(videoView, vlp);

        statusText = new TextView(this);
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        statusText.setBackgroundColor(Color.parseColor("#88000000"));
        int pad = ThemeTokens.dp(this, 12);
        statusText.setPadding(pad, pad, pad, pad);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        root.addView(statusText, slp);

        setContentView(root);

        String url = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        if (url == null || url.length() == 0) {
            statusText.setText("Invalid cast URL");
            return;
        }
        statusText.setText((title != null && title.length() > 0 ? title + "\n" : "") + "Loading...");

        MediaController mc = new MediaController(this);
        mc.setAnchorView(videoView);
        videoView.setMediaController(mc);
        videoView.setVideoURI(Uri.parse(url));

        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                statusText.setVisibility(View.GONE);
                videoView.start();
                DiagnosticLogger.log("CAST", "Playback started");
            }
        });
        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                statusText.setVisibility(View.VISIBLE);
                statusText.setText("Playback error (" + what + "/" + extra + ")");
                DiagnosticLogger.log("ERROR", "Cast playback error " + what + "/" + extra);
                return true;
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            if (videoView != null && videoView.isPlaying()) {
                videoView.pause();
            }
        } catch (Throwable ignored) {}
    }
}
