package dev.pages.vidpik;

import android.app.Activity;
import android.content.ContentUris;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView view;
    private TextView hint;
    private LinearLayout bar;
    private AudioManager audio;
    private SharedPreferences saved;
    private boolean locked, boosted;
    private int mode, resize, speed = 1;
    private float startValue;
    private long startPosition, targetPosition;
    private final float[] speeds = {0.5f, 1f, 1.25f, 1.5f, 2f};
    private final Runnable hideHint = () -> hint.setVisibility(View.GONE);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        saved = getSharedPreferences("positions", MODE_PRIVATE);

        ArrayList<MediaItem> items = new ArrayList<>();
        int index = 0;
        long[] ids = getIntent().getLongArrayExtra("ids");
        if (ids != null) {
            for (long id : ids) items.add(item(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)));
            index = getIntent().getIntExtra("index", 0);
        } else if (getIntent().getData() != null) {
            items.add(item(getIntent().getData()));
        }
        if (items.isEmpty()) {
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        view = new PlayerView(this);
        root.addView(view);
        hint = label("");
        hint.setTextSize(22);
        hint.setVisibility(View.GONE);
        root.addView(hint, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        bar = new LinearLayout(this);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.addView(bar, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        button("⟳ چرخش", v -> setRequestedOrientation(
                getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT
                        ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT));
        button("⛶ اندازه", v -> {
            int[] modes = {AspectRatioFrameLayout.RESIZE_MODE_FIT, AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    AspectRatioFrameLayout.RESIZE_MODE_FILL};
            String[] labels = {"متناسب", "بزرگ‌نمایی", "کشیده"};
            resize = (resize + 1) % 3;
            view.setResizeMode(modes[resize]);
            show(labels[resize]);
        });
        button("⏩ سرعت", v -> {
            speed = (speed + 1) % speeds.length;
            player.setPlaybackSpeed(speeds[speed]);
            show(speeds[speed] + "x");
        });
        button("🔒 قفل", v -> {
            locked = !locked;
            ((TextView) v).setText(locked ? "🔓 باز کردن" : "🔒 قفل");
            for (int i = 0; i < bar.getChildCount(); i++)
                if (bar.getChildAt(i) != v) bar.getChildAt(i).setVisibility(locked ? View.GONE : View.VISIBLE);
            view.setUseController(!locked);
            bar.setVisibility(View.VISIBLE);
        });
        setContentView(root);

        player = new ExoPlayer.Builder(this).build();
        player.setAudioAttributes(AudioAttributes.DEFAULT, true);
        view.setPlayer(player);
        view.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) v -> {
            if (!locked) bar.setVisibility(v);
        });
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException e) {
                Toast.makeText(PlayerActivity.this, "این ویدیو پخش نشد.", Toast.LENGTH_LONG).show();
            }
        });
        player.setMediaItems(items, index, saved.getLong(items.get(index).mediaId, 0));
        player.prepare();
        player.play();
        gestures();
    }

    private MediaItem item(Uri u) {
        return new MediaItem.Builder().setUri(u).setMediaId(u.toString()).build();
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setBackgroundColor(0x99000000);
        t.setPadding(28, 18, 28, 18);
        return t;
    }

    private void button(String s, View.OnClickListener l) {
        TextView t = label(s);
        t.setOnClickListener(l);
        bar.addView(t);
    }

    private void show(String s) {
        hint.setText(s);
        hint.setVisibility(View.VISIBLE);
        hint.removeCallbacks(hideHint);
        hint.postDelayed(hideHint, 800);
    }

    private void seek(long ms) {
        long end = player.getDuration() > 0 ? player.getDuration() : Long.MAX_VALUE;
        player.seekTo(Math.max(0, Math.min(end, ms)));
    }

    private float brightness() {
        float b = getWindow().getAttributes().screenBrightness;
        if (b >= 0) return b;
        return Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128) / 255f;
    }

    private void gestures() {
        GestureDetector detector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                mode = 0;
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (locked) bar.setVisibility(bar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                else if (view.isControllerFullyVisible()) view.hideController();
                else view.showController();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (locked) return true;
                if (e.getX() < view.getWidth() / 3f) {
                    seek(player.getCurrentPosition() - 10000);
                    show("⏪ ۱۰ ثانیه");
                } else if (e.getX() > view.getWidth() * 2 / 3f) {
                    seek(player.getCurrentPosition() + 10000);
                    show("۱۰ ثانیه ⏩");
                } else if (player.isPlaying()) player.pause();
                else player.play();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (locked || mode != 0) return;
                boosted = true;
                player.setPlaybackSpeed(2f);
                show("2x ⏩");
            }

            @Override
            public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                if (locked || boosted || a == null) return true;
                // Leave the screen edges to Android's own swipe gestures.
                if (a.getY() < view.getHeight() * 0.08f) return true;
                float x = b.getX() - a.getX(), y = a.getY() - b.getY();
                int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                if (mode == 0) {
                    if (Math.abs(x) > Math.abs(y)) {
                        mode = 1;
                        startPosition = targetPosition = player.getCurrentPosition();
                    } else if (a.getX() > view.getWidth() / 2f) {
                        mode = 2;
                        startValue = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
                    } else {
                        mode = 3;
                        startValue = brightness();
                    }
                }
                if (mode == 1) {
                    targetPosition = Math.max(0, startPosition + (long) (x / view.getWidth() * 90000));
                    if (player.getDuration() > 0) targetPosition = Math.min(targetPosition, player.getDuration());
                    show(DateUtils.formatElapsedTime(targetPosition / 1000));
                    return true;
                }
                float value = Math.max(0, Math.min(1, startValue + y / (view.getHeight() * 0.7f)));
                if (mode == 2) {
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(value * max), 0);
                    show("🔊 " + Math.round(value * 100) + "%");
                } else {
                    WindowManager.LayoutParams p = getWindow().getAttributes();
                    p.screenBrightness = Math.max(0.01f, value);
                    getWindow().setAttributes(p);
                    show("☀ " + Math.round(value * 100) + "%");
                }
                return true;
            }
        });
        view.setOnTouchListener((v, e) -> {
            detector.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                if (mode == 1) seek(targetPosition);
                if (boosted) player.setPlaybackSpeed(speeds[speed]);
                boosted = false;
                mode = 0;
            }
            return true;
        });
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player == null || player.getCurrentMediaItem() == null) return;
        long pos = player.getCurrentPosition();
        if (player.getPlaybackState() == Player.STATE_ENDED) pos = 0;
        saved.edit().putLong(player.getCurrentMediaItem().mediaId, pos).apply();
        player.pause();
    }

    @Override
    protected void onDestroy() {
        if (player != null) player.release();
        super.onDestroy();
    }
}
