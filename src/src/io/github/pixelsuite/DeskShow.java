package io.github.pixelsuite;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

final class DeskShow extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final int accent; private DeskArea area; private String key; private int value; private boolean grip;
    private final Runnable gone = () -> animate().alpha(0).setDuration(360).withEndAction(() -> { if (getParent() != null) ((ViewGroup) getParent()).removeView(DeskShow.this); }).start();
    private DeskShow(Context c, int accent) { super(c); this.accent = accent; setTag("desk.show"); setClickable(false); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); setAlpha(0); }
    static void show(Activity a, int accent, String key, int value) {
        ViewGroup root = (ViewGroup) a.getWindow().getDecorView(); DeskShow v = root.findViewWithTag("desk.show"); if (v == null) { v = new DeskShow(a, accent); root.addView(v, new ViewGroup.LayoutParams(-1, -1)); }
        v.key = key; v.value = value; v.grip = key.contains("grip"); final android.content.ContentResolver r = a.getContentResolver(); final DeskShow me = v; v.area = new DeskArea((k, first) -> k.equals(me.key) ? me.value : android.provider.Settings.Secure.getInt(r, k, first)); v.invalidate(); v.removeCallbacks(v.gone); if (v.getAlpha() < 1) { v.animate().cancel(); v.animate().alpha(1).setDuration(160).withEndAction(null).start(); } v.postDelayed(v.gone, 1100);
    }
    @Override protected void onDraw(Canvas c) {
        if (area == null) return; float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density; for (int side : new int[]{-1, 1}) {
            if (grip && (area.grips == 0 ? side < 0 : area.gripped(side))) { RectF g = area.grip(side, w, h, d); g.inset(-4 * d, -4 * d); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2 * d); paint.setColor(accent); paint.setAlpha(255); c.drawRoundRect(g, g.width() / 2, g.width() / 2, paint); }
        }
    }
}
