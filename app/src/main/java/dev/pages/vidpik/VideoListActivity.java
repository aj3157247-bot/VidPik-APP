package dev.pages.vidpik;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.format.DateUtils;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VideoListActivity extends Activity {
    private final ArrayList<Long> ids = new ArrayList<>();
    private final ArrayList<String> names = new ArrayList<>();
    private final ArrayList<Long> lengths = new ArrayList<>();
    private final ExecutorService worker = Executors.newFixedThreadPool(2);
    private android.widget.GridView list;
    private TextView count;
    private TextView empty;

    private String permission() {
        return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO" : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0F1020);
        box.setFitsSystemWindows(true);
        getWindow().setStatusBarColor(0xFF0F1020);
        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 10));
        TextView title = text("ویدیوهای من", 22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        count = text("", 13);
        count.setBackground(Ui.round(this, Ui.ACCENT, 20));
        count.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        head.addView(count);
        box.addView(head);
        empty = text("", 16);
        empty.setGravity(Gravity.CENTER);
        empty.setOnClickListener(v -> requestPermissions(new String[]{permission()}, 2));
        list = new android.widget.GridView(this);
        list.setNumColumns(2);
        list.setHorizontalSpacing(Ui.dp(this, 10));
        list.setVerticalSpacing(Ui.dp(this, 10));
        list.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        box.addView(empty);
        box.addView(list);
        setContentView(box);
        list.setOnItemClickListener((p, v, pos, id) -> {
            long[] all = new long[ids.size()];
            for (int i = 0; i < all.length; i++) all[i] = ids.get(i);
            startActivity(new Intent(this, PlayerActivity.class).putExtra("ids", all).putExtra("index", pos));
        });
        if (checkSelfPermission(permission()) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{permission()}, 2);
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        load();
    }

    private void load() {
        ids.clear();
        names.clear();
        lengths.clear();
        String[] cols = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION};
        try (Cursor c = getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cols, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            while (c != null && c.moveToNext()) {
                ids.add(c.getLong(0));
                names.add(c.getString(1));
                lengths.add(c.getLong(2));
            }
        } catch (SecurityException ignored) {
        }
        empty.setText(ids.isEmpty() ? "ویدیویی پیدا نشد.\nبرای دادن اجازهٔ دسترسی اینجا بزن." : "");
        empty.setPadding(30, ids.isEmpty() ? 200 : 0, 30, 0);
        empty.setVisibility(ids.isEmpty() ? View.VISIBLE : View.GONE);
        list.setAdapter(adapter);
        count.setText(ids.size() + " ویدیو");
    }

    private TextView text(String s, int sp) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        return t;
    }

    private final BaseAdapter adapter = new BaseAdapter() {
        public int getCount() { return ids.size(); }
        public Object getItem(int i) { return ids.get(i); }
        public long getItemId(int i) { return ids.get(i); }

        public View getView(int i, View old, ViewGroup parent) {
            VideoListActivity c = VideoListActivity.this;
            LinearLayout card = new LinearLayout(c);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Ui.round(c, 0xFF1B1D33, 14));
            card.setClipToOutline(true);
            android.widget.FrameLayout frame = new android.widget.FrameLayout(c);
            ImageView image = new ImageView(c);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(0xFF2A2D4A);
            frame.addView(image, -1, Ui.dp(c, 100));
            TextView time = text(DateUtils.formatElapsedTime(lengths.get(i) / 1000), 11);
            time.setBackground(Ui.round(c, 0xCC000000, 6));
            time.setPadding(Ui.dp(c, 6), Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2));
            android.widget.FrameLayout.LayoutParams corner = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT);
            corner.setMargins(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
            frame.addView(time, corner);
            card.addView(frame);
            TextView t = text(names.get(i), 13);
            t.setLines(2);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(Ui.dp(c, 8), Ui.dp(c, 6), Ui.dp(c, 8), Ui.dp(c, 8));
            card.addView(t);
            final long id = ids.get(i);
            worker.execute(() -> {
                try {
                    Bitmap b;
                    if (Build.VERSION.SDK_INT >= 29) {
                        Uri u = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id);
                        b = getContentResolver().loadThumbnail(u, new Size(320, 180), null);
                    } else {
                        b = MediaStore.Video.Thumbnails.getThumbnail(getContentResolver(), id,
                                MediaStore.Video.Thumbnails.MINI_KIND, null);
                    }
                    image.post(() -> image.setImageBitmap(b));
                } catch (Exception ignored) {
                }
            });
            return card;
        }
    };

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
