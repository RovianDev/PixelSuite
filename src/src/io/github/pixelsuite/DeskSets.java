package io.github.pixelsuite;

import android.content.Context;
import android.net.Uri;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

final class DeskSets {
    private DeskSets() {}
    static final String KEY = "pixelsuite_desk_sets", WHERE = "pixelsuite_desk_where", TILE = "pixelsuite_desk_button"; static final int MOST = 6, LONG = 24;

    static final int SIDE_RIGHT = 0, SIDE_LEFT = 1, ARC_RIGHT = 2, ARC_LEFT = 3, CORNER_RIGHT = 4, CORNER_LEFT = 5, BUTTON = 6, PLACES = 7;
    static final class One { int id; String name = ""; One(int id, String name) { this.id = id; this.name = name; } }

    private static String get(Context c, String key) { try { return Settings.Secure.getString(c.getContentResolver(), key); } catch (Throwable t) { return null; } }

    static ArrayList<One> all(Context c) {
        ArrayList<One> out = new ArrayList<One>(); String v = get(c, KEY); if (v != null) for (String one : v.split(",")) try { int cut = one.indexOf(':'); if (cut < 0) continue; int id = Integer.parseInt(one.substring(0, cut)); if (id < 1 || by(out, id) != null || out.size() == MOST) continue; out.add(new One(id, Uri.decode(one.substring(cut + 1)))); } catch (NumberFormatException odd) { continue; }
        if (out.isEmpty()) out.add(new One(1, "")); return out;
    }
    static One by(List<One> all, int id) { for (One o : all) if (o.id == id) return o; return null; }
    static String text(List<One> all) { StringBuilder b = new StringBuilder(); for (One o : all) b.append(b.length() == 0 ? "" : ",").append(o.id).append(':').append(safe(o.name)); return b.toString(); }
    private static String safe(String s) { return Uri.encode(s).replace("'", "%27").replace("(", "%28").replace(")", "%29").replace("*", "%2A").replace("!", "%21"); }
    static int free(List<One> all) { for (int i = 1; i <= MOST; i++) if (by(all, i) == null) return i; return 0; }

    static String usual(int id) { return id <= 1 ? "Workspace" : "Set " + id; }
    static String title(One o) { return o.name.isEmpty() ? String.valueOf(I18n.cs(usual(o.id))) : o.name; }
    static String clean(String s) { s = s.replaceAll("\\s+", " ").trim(); return s.length() > LONG ? s.substring(0, LONG).trim() : s; }

    static int[] where(Context c) {
        int[] out = where(get(c, WHERE), all(c)); int was = DeskArea.corners(number(c, PixelDesk.KEY)), arcs = number(c, DeskArea.ARCS); for (int i = 0; i < 2; i++) if ((was >> i & 1) != 0 && (arcs >> i & 1) == 0) out[ARC_RIGHT + i] = out[CORNER_RIGHT + i]; return out;
    }

    static void settle(Context c) {
        int was = DeskArea.corners(number(c, PixelDesk.KEY)); if (was == 0) return; android.content.ContentResolver r = c.getContentResolver(); String sets = text(where(c));
        Settings.Secure.putString(r, WHERE, sets); Settings.Secure.putInt(r, DeskArea.ARCS, number(c, DeskArea.ARCS) | was); Settings.Secure.putInt(r, PixelDesk.KEY, 4);
    }
    static boolean settled(Context c) { return DeskArea.corners(number(c, PixelDesk.KEY)) == 0; }
    private static int number(Context c, String key) { try { return Settings.Secure.getInt(c.getContentResolver(), key, 0); } catch (Throwable t) { return 0; } }
    static int[] where(String v, List<One> all) { int[] out = new int[PLACES]; String[] p = v == null ? new String[0] : v.split(","); for (int i = 0; i < PLACES; i++) { int id = 0; try { if (i < p.length) id = Integer.parseInt(p[i].trim()); } catch (NumberFormatException odd) { id = 0; } out[i] = by(all, id) == null ? all.get(0).id : id; } return out; }
    static String text(int[] where) { StringBuilder b = new StringBuilder(); for (int id : where) b.append(b.length() == 0 ? "" : ",").append(id); return b.toString(); }
    static int from(Context c, int place) { return where(c)[place]; }
    static int place(int side, boolean grip, boolean arc) { return (grip ? SIDE_RIGHT : arc ? ARC_RIGHT : CORNER_RIGHT) + (side < 0 ? 0 : 1); }

    static String key(String base, int id) { return id <= 1 ? base : base + "_" + id; }

    static boolean keep(Context c, List<One> all) { String v = text(all); return Settings.Secure.putString(c.getContentResolver(), KEY, v) && v.equals(get(c, KEY)); }
    static void dropUnnamed(Context c, int id) { ArrayList<One> all = all(c); One o = by(all, id); if (o != null && o.name.isEmpty() && all.size() > 1) { all.remove(o); keep(c, all); } }
    static boolean rename(Context c, int id, String name) { ArrayList<One> all = all(c); One o = by(all, id); if (o == null) return false; if (o.name.equals(name)) return true; o.name = name; return keep(c, all); }
}
