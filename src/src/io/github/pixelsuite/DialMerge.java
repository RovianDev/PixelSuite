package io.github.pixelsuite;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class DialMerge {
    private DialMerge() {}

    static final class Item {
        String title, url; ArrayList<Item> inside;
        Item(String title, String url) { this.title = title == null ? "" : title; this.url = url; }
        String key() { return inside == null ? "B" + url : "F" + title; }
        Item copy() { Item i = new Item(title, url); if (inside != null) { i.inside = new ArrayList<Item>(); for (Item x : inside) i.inside.add(x.copy()); } return i; }
    }

    static ArrayList<Item> read(String text) {
        ArrayList<Item> all = new ArrayList<Item>(); if (text == null) return all; Item open = null; HashSet<String> top = new HashSet<String>(), in = new HashSet<String>();
        for (String line : text.split("\n")) {
            boolean inner = line.startsWith(" B|"); if (inner) line = line.substring(1);
            if (line.startsWith("B|")) {
                int b = line.lastIndexOf('|'); if (b <= 1) continue; Item i = new Item(line.substring(2, b), line.substring(b + 1)); if (i.url.isEmpty() || i.url.equals("null")) continue; if (i.title.equals("null")) i.title = "";
                if (!inner) { open = null; if (top.add(i.key())) all.add(i); } else if (open != null && in.add(i.key())) open.inside.add(i);
            } else if (line.startsWith("F|")) {
                Item f = new Item(line.length() == 2 || line.equals("F|null") ? "Folder" : line.substring(2), null); f.inside = new ArrayList<Item>(); in.clear(); if (top.add(f.key())) { all.add(f); open = f; } else { for (Item o : all) if (o.key().equals(f.key())) { open = o; for (Item x : o.inside) in.add(x.key()); } }
            }
        }
        return all;
    }
    static String write(List<Item> all) {
        StringBuilder b = new StringBuilder(); for (Item i : all) if (i.inside == null) b.append("B|").append(i.title).append('|').append(i.url).append('\n'); else { b.append("F|").append(i.title).append('\n'); for (Item x : i.inside) b.append(" B|").append(x.title).append('|').append(x.url).append('\n'); } return b.toString();
    }
    static Map<String, Item> map(List<Item> all) { HashMap<String, Item> m = new HashMap<String, Item>(); for (Item i : all) m.put(i.key(), i); return m; }

    static Set<String> places(List<Item> all) { HashSet<String> s = new HashSet<String>(); for (Item i : all) if (i.inside == null) s.add("|" + i.url); else for (Item x : i.inside) s.add(i.title + "|" + x.url); return s; }

    static ArrayList<Item> merge(List<Item> base, List<Item> here, List<Item> there, Set<String> gone) { return merge(base, here, there, gone, ""); }
    private static ArrayList<Item> merge(List<Item> base, List<Item> here, List<Item> there, Set<String> gone, String folder) {
        Map<String, Item> b = map(base), h = map(here), t = map(there); HashMap<String, Item> out = new HashMap<String, Item>(); HashSet<String> keys = new HashSet<String>(h.keySet()); keys.addAll(t.keySet()); List<Item> none = Collections.<Item>emptyList();
        for (String k : keys) {
            Item x = h.get(k), y = t.get(k), z = b.get(k); boolean dir = k.startsWith("F");
            if (dir) {
                if (x != null && y != null) { Item f = new Item(x.title, null); f.inside = merge(z == null ? none : z.inside, x.inside, y.inside, gone, x.title); out.put(k, f); }
                else { Item one = x != null ? x : y; if (z == null) { out.put(k, one.copy()); continue; }
                    ArrayList<Item> rest = x != null ? merge(z.inside, x.inside, none, gone, one.title) : merge(z.inside, none, y.inside, gone, one.title); if (rest.isEmpty()) continue; Item f = new Item(one.title, null); f.inside = rest; out.put(k, f); }
                continue;
            }
            if (x != null && y != null) { Item i = new Item(z != null && z.title.equals(x.title) ? y.title : z == null ? y.title : x.title, x.url); out.put(k, i); }
            else if (x != null) { if (z == null && !gone.contains(folder + "|" + x.url)) out.put(k, x.copy()); }
            else if (z == null) out.put(k, y.copy());
        }

        boolean moved = !same(order(here, b, t), order(base, h, t)), theirs = !same(order(there, b, h), order(base, h, t)); List<Item> first = moved && !theirs ? here : there, second = first == here ? there : here; ArrayList<String> at = new ArrayList<String>();
        for (Item i : first) if (out.containsKey(i.key())) at.add(i.key()); String before = null; for (Item i : second) { String k = i.key(); if (!out.containsKey(k)) continue; if (!at.contains(k)) { int where = before == null ? 0 : at.indexOf(before) + 1; at.add(before == null && !at.isEmpty() && first == there && second.indexOf(i) != 0 ? at.size() : where, k); } before = k; }
        ArrayList<Item> all = new ArrayList<Item>(); for (String k : at) all.add(out.get(k)); return all;
    }
    private static ArrayList<String> order(List<Item> of, Map<String, Item> a, Map<String, Item> b) { ArrayList<String> s = new ArrayList<String>(); for (Item i : of) if (a.containsKey(i.key()) && b.containsKey(i.key())) s.add(i.key()); return s; }
    private static boolean same(List<String> a, List<String> b) { return a.equals(b); }

    static ArrayList<Item> settled(List<Item> base, List<Item> here, List<Item> asked) {
        if (asked == null) { ArrayList<Item> all = new ArrayList<Item>(); for (Item i : base) all.add(i.copy()); return all; } Map<String, Item> b = map(base), h = map(here), a = map(asked); ArrayList<Item> all = new ArrayList<Item>(); HashSet<String> did = new HashSet<String>(); ArrayList<Item> from = new ArrayList<Item>(asked); from.addAll(base);
        for (Item i : from) { String k = i.key(); if (!did.add(k)) continue; boolean in = h.containsKey(k), want = a.containsKey(k), use = in == want ? want : b.containsKey(k); if (!use) continue; Item n = (in == want && a.get(k) != null ? a.get(k) : b.get(k)).copy(); if (n.inside != null && h.get(k) != null) n.inside = settled(b.get(k) == null ? Collections.<Item>emptyList() : b.get(k).inside, h.get(k).inside, a.get(k) == null ? null : a.get(k).inside); else if (n.inside == null && h.get(k) != null && !h.get(k).title.equals(n.title) && b.get(k) != null) n.title = b.get(k).title; all.add(n); }

        if (!order(asked, h, map(all)).equals(order(here, a, map(all)))) { ArrayList<String> now = new ArrayList<String>(); for (Item i : here) now.add(i.key()); final HashMap<Item, Integer> rank = new HashMap<Item, Integer>(); int last = -1; for (Item i : all) { int at = now.indexOf(i.key()); last = at >= 0 ? at * 1000 : last + 1; rank.put(i, last); } Collections.sort(all, new java.util.Comparator<Item>() { @Override public int compare(Item x, Item y) { return rank.get(x) - rank.get(y); } }); }
        return all;
    }

    static boolean[] stay(int[] at) {
        int n = at.length; int[] len = new int[n], prev = new int[n]; int best = -1; for (int i = 0; i < n; i++) { prev[i] = -1; len[i] = at[i] < 0 ? 0 : 1; if (at[i] < 0) continue; for (int j = 0; j < i; j++) if (at[j] >= 0 && at[j] < at[i] && len[j] + 1 > len[i]) { len[i] = len[j] + 1; prev[i] = j; } if (best < 0 || len[i] > len[best]) best = i; }
        boolean[] keep = new boolean[n]; for (int i = best; i >= 0; i = prev[i]) keep[i] = true; return keep;
    }
}
