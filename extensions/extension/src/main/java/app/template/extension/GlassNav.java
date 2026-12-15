package app.template.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Toast;
import android.widget.TextView;

@SuppressWarnings("unused")
public class GlassNav {
    // Настройки стекла: долгое нажатие на первую вкладку панели
    static final String[] KEYS = {"blur", "alpha", "radius", "margin"};
    static final String[] NAMES = {"Размытие", "Плотность, %", "Скругление", "Отступ"};
    static final int[] MAX = {40, 100, 32, 32};
    static final int[] value = {18, 45, 32, 12};

    public static void init(Activity activity) {
        if (Build.VERSION.SDK_INT < 31) return;
        new Handler(Looper.getMainLooper()).post(() -> find(activity, 0));
    }

    private static void find(Activity a, int tries) {
        View bar = locate(a);
        if (bar != null) { apply(bar); return; }
        if (tries < 20) new Handler(Looper.getMainLooper()).postDelayed(() -> find(a, tries + 1), 500);
        else Toast.makeText(a, "Glass: панель не найдена", Toast.LENGTH_LONG).show();
    }

    // Сначала пробуем по id, если не вышло, ищем внизу экрана контейнер с 4+ кликабельными кнопками
    private static View locate(Activity a) {
        for (String n : new String[]{"pivot_bar", "bottom_bar", "navigation_bar"}) {
            int id = a.getResources().getIdentifier(n, "id", a.getPackageName());
            View v = id == 0 ? null : a.findViewById(id);
            if (v != null && v.getHeight() > 0) return v;
        }
        View root = a.getWindow().getDecorView();
        View[] best = new View[1];
        scan(root, root.getHeight(), root.getWidth(), a.getResources().getDisplayMetrics().density, best);
        return best[0];
    }

    private static void scan(View v, int rootH, int rootW, float d, View[] best) {
        if (!(v instanceof ViewGroup) || v.getVisibility() != View.VISIBLE) return;
        ViewGroup g = (ViewGroup) v;
        int h = g.getHeight();
        if (h >= 40 * d && h <= 120 * d && g.getWidth() >= rootW * 0.9f) {
            int[] loc = new int[2];
            g.getLocationOnScreen(loc);
            if (loc[1] + h >= rootH - 140 * d && clickables(g) >= 4
                    && (best[0] == null || h <= best[0].getHeight())) best[0] = g;
        }
        for (int i = 0; i < g.getChildCount(); i++) scan(g.getChildAt(i), rootH, rootW, d, best);
    }

    private static int clickables(View v) {
        int n = v.isClickable() ? 1 : 0;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += clickables(g.getChildAt(i));
        }
        return n;
    }

    private static void apply(View bar) {
        SharedPreferences prefs = bar.getContext().getSharedPreferences("glass_nav", 0);
        for (int i = 0; i < KEYS.length; i++) value[i] = prefs.getInt(KEYS[i], value[i]);
        float d = bar.getResources().getDisplayMetrics().density;
        if (bar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
            int m = (int) (value[3] * d);
            p.setMargins(m, p.topMargin, m, m);
            bar.setLayoutParams(p);
        }
        bar.setBackground(new Glass(bar, d));
        if (bar instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) bar;
            for (int i = 0; i < g.getChildCount(); i++) g.getChildAt(i).setBackground(null);
        }
        bar.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), value[2] * d);
            }
        });
        bar.setClipToOutline(true);
        bar.getViewTreeObserver().addOnScrollChangedListener(bar::invalidate);

        View tab = firstClickable(bar);
        if (tab != null) tab.setOnLongClickListener(v -> { settings(bar); return true; });
    }

    private static View firstClickable(View v) {
        if (!(v instanceof ViewGroup)) return null;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.isClickable()) return c;
            View found = firstClickable(c);
            if (found != null) return found;
        }
        return null;
    }

    private static void settings(View bar) {
        Context ctx = bar.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * d);
        list.setPadding(pad, pad, pad, pad);
        for (int i = 0; i < KEYS.length; i++) {
            final int n = i;
            TextView label = new TextView(ctx);
            label.setText(NAMES[i] + ": " + value[i]);
            SeekBar seek = new SeekBar(ctx);
            seek.setMax(MAX[i]);
            seek.setProgress(value[i]);
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                    value[n] = p;
                    label.setText(NAMES[n] + ": " + p);
                    refresh(bar);
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {
                    ctx.getSharedPreferences("glass_nav", 0).edit().putInt(KEYS[n], value[n]).apply();
                }
            });
            list.addView(label);
            list.addView(seek);
        }
        new AlertDialog.Builder(ctx).setTitle("Стекло").setView(list)
                .setPositiveButton("Готово", null).show();
    }

    private static void refresh(View bar) {
        if (bar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams p = (ViewGroup.MarginLayoutParams) bar.getLayoutParams();
            int m = (int) (value[3] * bar.getResources().getDisplayMetrics().density);
            p.setMargins(m, p.topMargin, m, m);
            bar.setLayoutParams(p);
        }
        bar.invalidateOutline();
        bar.invalidate();
    }

    static class Glass extends Drawable {
        private final View bar;
        private final float d;
        private final RenderNode node = new RenderNode("glass");
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glass(View bar, float d) {
            this.bar = bar;
            this.d = d;
        }

        @Override public void draw(Canvas c) {
            int w = bar.getWidth(), h = bar.getHeight();
            if (c.isHardwareAccelerated()) {
                float blur = value[0] * d;
                node.setRenderEffect(blur > 0 ? RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP) : null);
                node.setPosition(0, 0, w, h);
                RecordingCanvas r = node.beginRecording();
                int[] me = new int[2];
                bar.getLocationInWindow(me);
                behind(r, bar, me);
                node.endRecording();
                c.drawRenderNode(node);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(value[1] * 255 / 100, 40, 40, 48));
            c.drawRect(0, 0, w, h, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d);
            paint.setColor(Color.argb(56, 255, 255, 255));
            c.drawRoundRect(d / 2, d / 2, w - d / 2, h - d / 2, value[2] * d, value[2] * d, paint);
        }

        // Рисует всё, что лежит под панелью
        private void behind(Canvas c, View v, int[] me) {
            if (!(v.getParent() instanceof ViewGroup)) return;
            ViewGroup parent = (ViewGroup) v.getParent();
            behind(c, parent, me);
            int[] at = new int[2];
            for (int i = 0; i < parent.indexOfChild(v); i++) {
                View s = parent.getChildAt(i);
                if (s.getVisibility() != View.VISIBLE) continue;
                s.getLocationInWindow(at);
                c.save();
                c.translate(at[0] - me[0], at[1] - me[1] + bar.getHeight());
                s.draw(c);
                c.restore();
            }
        }

        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
