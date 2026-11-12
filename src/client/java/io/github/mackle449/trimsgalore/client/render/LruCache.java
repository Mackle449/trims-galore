package io.github.mackle449.trimsgalore.client.render;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Least-recently-used cache bounded by total weight (entry count by default, bytes for textures) that hands
 * evicted/cleared values to a releaser. Pure Java (no Minecraft types) so it is unit-testable without a GL context.
 * Not thread-safe: render code uses it from the render thread only.
 */
public final class LruCache<K, V> {
	/** How many failed keys a weight-bounded cache remembers. */
	private static final int MAX_FAILED = 256;

	private final long maxWeight;
	private final ToLongFunction<? super V> weigher;
	private final int maxFailed;
	private final Consumer<? super V> releaser;
	private final LinkedHashMap<K, Slot<V>> map = new LinkedHashMap<>(16, 0.75f, true);
	private long totalWeight;
	/** Keys whose factory returned null: remembered (bounded, LRU) so a failing build is attempted once, not every call. */
	private final LinkedHashMap<K, Boolean> failed = new LinkedHashMap<>(16, 0.75f, true);

	private record Slot<V>(V value, long weight) {
	}

	/** A cache of at most {@code maxEntries} entries. */
	public LruCache(int maxEntries, Consumer<? super V> releaser) {
		this(maxEntries, v -> 1L, Math.max(1, maxEntries), releaser);
	}

	/**
	 * A cache whose entries' weights sum to at most {@code maxWeight}; an entry heavier than that on its own is kept
	 * (alone) rather than refused. Weights are read once, when an entry is stored.
	 */
	public LruCache(long maxWeight, ToLongFunction<? super V> weigher, Consumer<? super V> releaser) {
		this(maxWeight, weigher, MAX_FAILED, releaser);
	}

	private LruCache(long maxWeight, ToLongFunction<? super V> weigher, int maxFailed, Consumer<? super V> releaser) {
		if (maxWeight < 1) {
			throw new IllegalArgumentException("the bound must be >= 1, got " + maxWeight);
		}
		this.maxWeight = maxWeight;
		this.weigher = Objects.requireNonNull(weigher);
		this.maxFailed = maxFailed;
		this.releaser = Objects.requireNonNull(releaser);
	}

	/** Returns the cached value (marking it most recently used) or builds, stores and returns it.
	 * If the factory returns null the key is negative-cached (until {@link #clear()}) and null is returned without retrying. */
	public V getOrCreate(K key, Function<? super K, ? extends V> factory) {
		Slot<V> existing = map.get(key);
		if (existing != null) {
			return existing.value();
		}
		if (failed.containsKey(key)) {
			return null;
		}
		V created = factory.apply(key);
		if (created == null) {
			failed.put(key, Boolean.TRUE);
			if (failed.size() > maxFailed) {
				Iterator<K> it = failed.keySet().iterator();
				it.next();
				it.remove();
			}
			return null;
		}
		long weight = weigher.applyAsLong(created);
		if (weight < 0) {
			throw new IllegalArgumentException("negative weight " + weight);
		}
		Slot<V> previous = map.put(key, new Slot<>(created, weight));
		if (previous != null) { // the factory re-entered for this key; keep the newer value
			release(previous);
		}
		totalWeight += weight;
		evictOverflow();
		return created;
	}

	/** Evicts from the least-recently-used end; the entry just inserted is the most recent, so it is never evicted. */
	private void evictOverflow() {
		Iterator<Slot<V>> it = map.values().iterator();
		while (totalWeight > maxWeight && map.size() > 1 && it.hasNext()) {
			Slot<V> eldest = it.next();
			it.remove();
			release(eldest);
		}
	}

	private void release(Slot<V> slot) {
		totalWeight -= slot.weight();
		releaser.accept(slot.value());
	}

	/** Releases and forgets the entry for {@code key}, if cached; true if it was. */
	public boolean remove(K key) {
		Slot<V> slot = map.remove(key);
		if (slot != null) {
			release(slot);
		}
		return slot != null;
	}

	public int size() {
		return map.size();
	}

	/** The summed weight of the cached entries (the entry count for a count-bounded cache). */
	public long weight() {
		return totalWeight;
	}

	public long maxWeight() {
		return maxWeight;
	}

	public int maxEntries() {
		return (int) Math.min(Integer.MAX_VALUE, maxWeight);
	}

	/** Releases every entry, forgets recorded failures and empties the cache. */
	public void clear() {
		failed.clear();
		Iterator<Slot<V>> it = map.values().iterator();
		while (it.hasNext()) {
			Slot<V> slot = it.next();
			it.remove();
			release(slot);
		}
	}
}
