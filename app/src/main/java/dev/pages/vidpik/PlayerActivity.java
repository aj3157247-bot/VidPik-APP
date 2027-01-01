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
    private FrameLayout controls;
    private LinearLayout bar, center;
    private TextView title, current, total, play, lock, speedButton;
    private android.widget.SeekBar seekBar;
    private boolean dragging, shown = true;
    private String titledId;
    private final Runnable hideControls = () -> setControls(false);
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long d = Math.max(0, player.getDuration()), p = player.getCurrentPosition();
            if (!dragging) {
                current.setText(DateUtils.formatElapsedTime(p / 1000));
                seekBar.setProgress(d > 0 ? (int) (p * 1000 / d) : 0);
            }
            total.setText(DateUtils.formatElapsedTime(d / 1000));
            play.setForeground(new android.graphics.drawable.InsetDrawable(
                    Ui.icon(player.getPlayWhenReady() ? "pause" : "play", Color.WHITE), Ui.dp(PlayerActivity.this, 20)));
            MediaItem m = player.getCurrentMediaItem();
            if (m != null && !m.mediaId.equals(titledId)) {
                titledId = m.mediaId;
                title.setText(name(Uri.parse(titledId)));
            }
            controls.postDelayed(this, 500);
        }
    };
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
        view.setUseController(false);
        controls = new FrameLayout(this);
        controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.addView(controls);
        build();
        setContentView(root);

        player = new ExoPlayer.Builder(this).build();
        player.setAudioAttributes(AudioAttributes.DEFAULT, true);
        view.setPlayer(player);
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
        controls.post(tick);
        setControls(true);
    }

    private String name(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u,
                new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        }
        return "";
    }

    private TextView round(String icon, int size, int background, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setBackground(Ui.round(this, background, size));
        t.setOnClickListener(v -> {
            setControls(true);
            l.onClick(v);
        });
        int px = Ui.dp(this, size), pad = Ui.dp(this, 7);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px, px);
        p.setMargins(pad, 0, pad, 0);
        t.setLayoutParams(p);
        if (icon != null) {
            android.graphics.drawable.LayerDrawable small = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{Ui.icon(icon, Color.WHITE)});
            int in = px / 4;
            small.setLayerInset(0, in, in, in, in);
            android.graphics.drawable.LayerDrawable both = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{Ui.round(this, background, size), small});
            both.setLayerInset(1, in, in, in, in);
            t.setBackground(both);
        }
        return t;
    }

    private TextView chip(String s, View.OnClickListener l) {
        TextView t = Ui.text(this, s, 13, Color.WHITE);
        t.setBackground(Ui.round(this, 0x33FFFFFF, 20));
        t.setOnClickListener(v -> {
            setControls(true);
            l.onClick(v);
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
        p.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        t.setLayoutParams(p);
        return t;
    }

    private android.graphics.drawable.GradientDrawable shade(boolean top) {
        return new android.graphics.drawable.GradientDrawable(top
                ? android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM
                : android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xDD000000, 0});
    }

    private void build() {
        int d = Ui.dp(this, 12);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(shade(true));
        top.setPadding(d, d * 3, d, d * 3);
        top.addView(round("back", 40, 0x33FFFFFF, v -> finish()));
        title = Ui.text(this, "", 15, Color.WHITE);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        lock = round("lock", 40, 0x33FFFFFF, v -> toggleLock());
        top.addView(lock);
        controls.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        center = new LinearLayout(this);
        center.setGravity(Gravity.CENTER_VERTICAL);
        center.addView(round("prev", 46, 0x55000000, v -> player.seekToPrevious()));
        TextView back = round(null, 52, 0x55000000, v -> seek(player.getCurrentPosition() - 10000));
        back.setText("-10");
        center.addView(back);
        play = round(null, 72, Ui.ACCENT, v -> {
            if (player.isPlaying()) player.pause();
            else {
                if (player.getPlaybackState() == Player.STATE_ENDED) player.seekTo(0);
                player.play();
            }
        });
        center.addView(play);
        TextView ahead = round(null, 52, 0x55000000, v -> seek(player.getCurrentPosition() + 10000));
        ahead.setText("+10");
        center.addView(ahead);
        center.addView(round("next", 46, 0x55000000, v -> player.seekToNext()));
        for (TextView t : new TextView[]{back, ahead}) {
            t.setTextColor(Color.WHITE);
            t.setGravity(Gravity.CENTER);
        }
        controls.addView(center, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackground(shade(false));
        bar.setPadding(d, d * 3, d, d * 2);
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        current = Ui.text(this, "", 12, Color.WHITE);
        total = Ui.text(this, "", 12, Color.WHITE);
        seekBar = new android.widget.SeekBar(this);
        seekBar.setMax(1000);
        seekBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        seekBar.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        seekBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar s, int v, boolean user) {
                if (user) current.setText(DateUtils.formatElapsedTime(Math.max(0, player.getDuration()) * v / 1000000));
            }
            public void onStartTrackingTouch(android.widget.SeekBar s) {
                dragging = true;
                controls.removeCallbacks(hideControls);
            }
            public void onStopTrackingTouch(android.widget.SeekBar s) {
                dragging = false;
                seek(Math.max(0, player.getDuration()) * s.getProgress() / 1000);
                setControls(true);
            }
        });
        line.addView(current);
        line.addView(seekBar, new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(total);
        bar.addView(line);
        LinearLayout tools = new LinearLayout(this);
        tools.setPadding(0, d, 0, 0);
        speedButton = chip("سرعت 1x", v -> {
            speed = (speed + 1) % speeds.length;
            player.setPlaybackSpeed(speeds[speed]);
            speedButton.setText("سرعت " + speeds[speed] + "x");
        });
        tools.addView(speedButton);
        tools.addView(chip("اندازهٔ تصویر", v -> {
            int[] modes = {AspectRatioFrameLayout.RESIZE_MODE_FIT, AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                    AspectRatioFrameLayout.RESIZE_MODE_FILL};
            String[] labels = {"متناسب", "بزرگ‌نمایی", "کشیده"};
            resize = (resize + 1) % 3;
            view.setResizeMode(modes[resize]);
            show(labels[resize]);
        }));
        tools.addView(chip("چرخش صفحه", v -> setRequestedOrientation(
                getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT
                        ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT)));
        bar.addView(tools);
        controls.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private void toggleLock() {
        locked = !locked;
        center.setVisibility(locked ? View.GONE : View.VISIBLE);
        bar.setVisibility(locked ? View.GONE : View.VISIBLE);
        title.setVisibility(locked ? View.INVISIBLE : View.VISIBLE);
        ((LinearLayout) lock.getParent()).getChildAt(0).setVisibility(locked ? View.INVISIBLE : View.VISIBLE);
        show(locked ? "صفحه قفل شد" : "قفل باز شد");
    }

    private void setControls(boolean visible) {
        shown = visible;
        controls.setVisibility(visible ? View.VISIBLE : View.GONE);
        controls.removeCallbacks(hideControls);
        if (visible) controls.postDelayed(hideControls, 4000);
    }

    private MediaItem item(Uri u) {
        return new MediaItem.Builder().setUri(u).setMediaId(u.toString()).build();
    }

    private TextView label(String s) {
        TextView t = Ui.text(this, s, 14, Color.WHITE);
        t.setBackground(Ui.round(this, 0xCC15162B, 16));
        t.setPadding(40, 26, 40, 26);
        return t;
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
                setControls(!shown);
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
        if (controls != null) {
            controls.removeCallbacks(tick);
            controls.removeCallbacks(hideControls);
        }
        if (player != null) player.release();
        super.onDestroy();
    }
}
