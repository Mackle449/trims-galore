package io.github.mackle449.trimsgalore.client.render;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Size-bounded least-recently-used cache that hands evicted/cleared values to a releaser.
 * Pure Java (no Minecraft types) so it is unit-testable without a GL context. Not thread-safe:
 * render code uses it from the render thread only.
 */
public final class LruCache<K, V> {
	private final int maxEntries;
	private final Consumer<? super V> releaser;
	private final LinkedHashMap<K, V> map = new LinkedHashMap<>(16, 0.75f, true);
	/** Keys whose factory returned null: remembered (bounded, LRU) so a failing build is attempted once, not every call. */
	private final LinkedHashMap<K, Boolean> failed = new LinkedHashMap<>(16, 0.75f, true);

	public LruCache(int maxEntries, Consumer<? super V> releaser) {
		if (maxEntries < 1) {
			throw new IllegalArgumentException("maxEntries must be >= 1, got " + maxEntries);
		}
		this.maxEntries = maxEntries;
		this.releaser = Objects.requireNonNull(releaser);
	}

	/** Returns the cached value (marking it most recently used) or builds, stores and returns it.
	 * If the factory returns null the key is negative-cached (until {@link #clear()}) and null is returned without retrying. */
	public V getOrCreate(K key, Function<? super K, ? extends V> factory) {
		V existing = map.get(key);
		if (existing != null) {
			return existing;
		}
		if (failed.containsKey(key)) {
			return null;
		}
		V created = factory.apply(key);
		if (created == null) {
			failed.put(key, Boolean.TRUE);
			if (failed.size() > maxEntries) {
				Iterator<K> it = failed.keySet().iterator();
				it.next();
				it.remove();
			}
			return null;
		}
		map.put(key, created);
		evictOverflow();
		return created;
	}

	/** Evicts from the least-recently-used end; the entry just inserted is the most recent, so it is never first. */
	private void evictOverflow() {
		Iterator<V> it = map.values().iterator();
		while (map.size() > maxEntries && it.hasNext()) {
			V eldest = it.next();
			it.remove();
			releaser.accept(eldest);
		}
	}

	public int size() {
		return map.size();
	}

	public int maxEntries() {
		return maxEntries;
	}

	/** Releases every entry, forgets recorded failures and empties the cache. */
	public void clear() {
		failed.clear();
		Iterator<V> it = map.values().iterator();
		while (it.hasNext()) {
			V v = it.next();
			it.remove();
			releaser.accept(v);
		}
	}
}
