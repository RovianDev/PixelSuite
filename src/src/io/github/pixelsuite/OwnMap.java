package io.github.pixelsuite;

import android.view.View;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

final class OwnMap<K extends View, V> extends AbstractMap<K, V> {
    private static final AtomicInteger sNext = new AtomicInteger(0x7e5d0001);
    private final int id = sNext.getAndIncrement();
    private final WeakHashMap<K, Boolean> keys = new WeakHashMap<K, Boolean>();

    @SuppressWarnings("unchecked") @Override public V get(Object k) { return k instanceof View ? (V) ((View) k).getTag(id) : null; }
    @Override public boolean containsKey(Object k) { return k != null && keys.containsKey(k); }
    @Override public V put(K k, V v) { V was = get(k); k.setTag(id, v); keys.put(k, true); return was; }
    @Override public V remove(Object k) { if (!containsKey(k)) return null; V was = get(k); ((View) k).setTag(id, null); keys.remove(k); return was; }
    @Override public void clear() { for (K k : new java.util.ArrayList<K>(keys.keySet())) if (k != null) remove(k); }
    @Override public int size() { return keys.size(); }
    @Override public Set<Map.Entry<K, V>> entrySet() {
        return new AbstractSet<Map.Entry<K, V>>() {
            @Override public int size() { return keys.size(); }
            @Override public Iterator<Map.Entry<K, V>> iterator() {
                final Iterator<K> all = new java.util.ArrayList<K>(keys.keySet()).iterator();
                return new Iterator<Map.Entry<K, V>>() {
                    private K last;
                    @Override public boolean hasNext() { return all.hasNext(); }
                    @Override public Map.Entry<K, V> next() { last = all.next(); return new SimpleEntry<K, V>(last, last == null ? null : OwnMap.this.get(last)); }
                    @Override public void remove() { if (last != null) OwnMap.this.remove(last); }
                };
            }
        };
    }
}
