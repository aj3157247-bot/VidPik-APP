package dev.pages.vidpik;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.Gravity;
import android.widget.TextView;

/** Icons and shapes drawn in code, on a 24x24 grid. */
final class Ui {
    static final int ACCENT = 0xFF6C5CE7;

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView text(Context c, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    static Drawable icon(final String name, final int color) {
        return new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            void shape(Canvas c, float... v) {
                Path path = new Path();
                path.moveTo(v[0], v[1]);
                for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]);
                path.close();
                c.drawPath(path, p);
            }

            @Override
            public void draw(Canvas c) {
                Rect b = getBounds();
                c.save();
                c.translate(b.left, b.top);
                c.scale(b.width() / 24f, b.height() / 24f);
                p.setColor(color);
                p.setStyle(Paint.Style.FILL);
                p.setStrokeWidth(2);
                switch (name) {
                    case "play": shape(c, 7, 4, 20, 12, 7, 20); break;
                    case "pause": c.drawRect(6, 4, 10, 20, p); c.drawRect(14, 4, 18, 20, p); break;
                    case "next": shape(c, 5, 5, 16, 12, 5, 19); c.drawRect(16, 5, 19, 19, p); break;
                    case "prev": shape(c, 19, 5, 8, 12, 19, 19); c.drawRect(5, 5, 8, 19, p); break;
                    default:
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeCap(Paint.Cap.ROUND);
                        if (name.equals("back")) {
                            c.drawLine(4, 12, 20, 12, p); c.drawLine(4, 12, 10, 6, p); c.drawLine(4, 12, 10, 18, p);
                        } else if (name.equals("lock") || name.equals("unlock")) {
                            c.drawRoundRect(5, 11, 19, 21, 2, 2, p);
                            c.drawArc(8, 3, 16, 13, 180, name.equals("lock") ? 180 : 140, false, p);
                        } else if (name.equals("rotate")) {
                            c.drawArc(4, 4, 20, 20, -30, 300, false, p);
                            c.drawLine(19, 8, 19, 3, p); c.drawLine(19, 8, 14, 8, p);
                        } else {
                            float[] l = {4,9,4,4, 4,4,9,4, 15,4,20,4, 20,4,20,9, 20,15,20,20, 20,20,15,20, 9,20,4,20, 4,20,4,15};
                            c.drawLines(l, p);
                        }
                }
                c.restore();
            }

            @Override public void setAlpha(int a) { p.setAlpha(a); }
            @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }
}
