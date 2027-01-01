package io.github.pixelsuite;

import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;

final class PairMelt {
    final String below, other; private volatile AutoPairs.Part mine, its; private volatile Bitmap right, left; private volatile long since;
    private final Bitmap soft = Bitmap.createBitmap(AutoPairs.SOFT, AutoPairs.SOFT, Bitmap.Config.ARGB_8888); private final int[] px = new int[AutoPairs.SOFT * AutoPairs.SOFT];

    PairMelt(final PackageManager pm, String below, String other, final int n, final Runnable ready) {
        this.below = below; this.other = other; final String a = below, b = other; final int m = Math.max(96, Math.min(192, n));
        new Thread(() -> { try { AutoPairs.Part one = AutoPairs.part(pm, a, m); its = AutoPairs.part(pm, b, m); mine = one; since = SystemClock.uptimeMillis(); ready.run(); right = AutoPairs.icon(pm, a, b, n); left = AutoPairs.icon(pm, b, a, n); Health.solved("AutoSplit", "Melting icons"); ready.run(); } catch (Throwable t) { Health.problem("AutoSplit", "Melting icons", "Two apps don't melt into one while you hold one over the other: " + t); } }, "Pair").start();
    }

    float ripe() { return since == 0 ? 0 : Math.min(1, (SystemClock.uptimeMillis() - since) / 140f); }
    private static float ease(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }

    Bitmap done(float way) { return way > 0 ? right : left; }

    float gone(float m) { return ease(m * 1.05f) * ripe(); }

    void draw(Canvas c, float x, float y, float size, float m, float way, float a) {
        AutoPairs.Part one = mine, two = its; if (one == null || two == null || a <= .004f) return; float e = Math.max(0, Math.min(1.12f, m * Math.abs(way))) * ripe(); int all = a < .996f ? c.saveLayerAlpha(x - size, y - size, x + size, y + size, Math.round(255 * a)) : c.save();
        AutoPairs.paint(c, one, two, x, y, size, e, way >= 0 ? 1 : -1, true, soft, px); c.restoreToCount(all);
    }
}
