package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LruCacheTest {
	@Test
	void neverExceedsBoundAndEvictsLeastRecentlyUsed() {
		List<String> released = new ArrayList<>();
		LruCache<Integer, String> cache = new LruCache<>(3, released::add);
		for (int i = 0; i < 3; i++) {
			cache.getOrCreate(i, k -> "v" + k);
		}
		cache.getOrCreate(0, k -> "never"); // touch 0: LRU order is now 1, 2, 0
		cache.getOrCreate(3, k -> "v" + k);
		assertEquals(3, cache.size());
		assertEquals(List.of("v1"), released);
		cache.getOrCreate(4, k -> "v" + k);
		assertEquals(List.of("v1", "v2"), released);
		for (int i = 5; i < 50; i++) {
			cache.getOrCreate(i, k -> "v" + k);
			assertEquals(3, cache.size());
		}
		assertEquals(47, released.size());
	}

	@Test
	void hitDoesNotRebuild() {
		LruCache<String, String> cache = new LruCache<>(2, v -> { });
		cache.getOrCreate("a", k -> "first");
		assertEquals("first", cache.getOrCreate("a", k -> "second"));
	}

	@Test
	void clearReleasesEverything() {
		List<String> released = new ArrayList<>();
		LruCache<Integer, String> cache = new LruCache<>(5, released::add);
		cache.getOrCreate(1, k -> "a");
		cache.getOrCreate(2, k -> "b");
		cache.clear();
		assertEquals(0, cache.size());
		assertEquals(List.of("a", "b"), released);
	}

	@Test
	void nullFactoryResultIsNotStored() {
		LruCache<Integer, String> cache = new LruCache<>(2, v -> { });
		assertNull(cache.getOrCreate(1, k -> null));
		assertEquals(0, cache.size());
	}

	@Test
	void rejectsNonPositiveBound() {
		assertThrows(IllegalArgumentException.class, () -> new LruCache<Integer, Integer>(0, v -> { }));
	}

	@Test
	void failingKeyIsBuiltOnceUntilCleared() {
		LruCache<Integer, String> cache = new LruCache<>(2, v -> { });
		int[] calls = {0};
		for (int i = 0; i < 5; i++) {
			assertNull(cache.getOrCreate(1, k -> {
				calls[0]++;
				return null;
			}));
		}
		assertEquals(1, calls[0]);
		cache.clear();
		cache.getOrCreate(1, k -> {
			calls[0]++;
			return null;
		});
		assertEquals(2, calls[0]);
	}
}
