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
    private ListView list;
    private TextView empty;

    private String permission() {
        return Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_VIDEO" : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#121218"));
        empty = text("", 16);
        empty.setGravity(Gravity.CENTER);
        empty.setOnClickListener(v -> requestPermissions(new String[]{permission()}, 2));
        list = new ListView(this);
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
            float d = getResources().getDisplayMetrics().density;
            LinearLayout row = new LinearLayout(VideoListActivity.this);
            row.setPadding((int) (10 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
            row.setGravity(Gravity.CENTER_VERTICAL);
            ImageView image = new ImageView(VideoListActivity.this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(Color.DKGRAY);
            row.addView(image, new LinearLayout.LayoutParams((int) (110 * d), (int) (64 * d)));
            TextView t = text(names.get(i) + "\n" + DateUtils.formatElapsedTime(lengths.get(i) / 1000), 14);
            t.setMaxLines(3);
            t.setPadding((int) (12 * d), 0, (int) (12 * d), 0);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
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
            return row;
        }
    };

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
