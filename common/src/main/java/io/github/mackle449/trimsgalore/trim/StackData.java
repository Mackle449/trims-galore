package io.github.mackle449.trimsgalore.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

/**
 * 1.20.1's stand-in for an item component: a value in the stack's NBT under the component's 1.21.1 id, written by the
 * same codec. Reads are cached ({@link Cache}); callers never see the stack's own, mutable, tag.
 *
 * @param key   the component id, e.g. {@code trimsgalore:trim}
 * @param codec the component's codec
 */
public record StackData<T>(String key, Codec<T> codec) {
	/** The value, or null: not there, unreadable, or no registries to read it with ({@link RegistryView}). */
	public T get(ItemStack stack) {
		CompoundTag tag = stack.getTag(); // null on most stacks: the per-frame fast path
		Tag raw = tag == null ? null : tag.get(key);
		if (raw == null || stack.isEmpty()) {
			return null;
		}
		RegistryAccess registries = RegistryView.current();
		return registries == null ? null : Cache.get(this, raw, registries);
	}

	public boolean has(ItemStack stack) {
		return get(stack) != null;
	}

	/** Writes the value; throws if the codec refuses it (or it holds a registry entry and there are no registries). */
	public void set(ItemStack stack, T value) {
		RegistryAccess registries = RegistryView.current();
		DynamicOps<Tag> ops = registries == null ? NbtOps.INSTANCE : RegistryOps.create(NbtOps.INSTANCE, registries);
		stack.getOrCreateTag().put(key, codec.encodeStart(ops, value).getOrThrow(false, error -> {
		}));
	}

	public void remove(ItemStack stack) {
		stack.removeTagKey(key); // drops an emptied tag, so the stack stacks with plain ones again
	}

	/** Decoded values by tag value and registry set; failed decodes too, so a bad tag warns once and stays untouched. */
	static final class Cache {
		static final int MAX_ENTRIES = 1024;

		/** {@code data} and {@code registries} by identity: client and integrated server never see each other's holders. */
		private record Key(StackData<?> data, Tag raw, RegistryAccess registries) {
			@Override
			public boolean equals(Object o) {
				return o instanceof Key k && data == k.data && registries == k.registries && raw.equals(k.raw);
			}

			@Override
			public int hashCode() {
				return 31 * (31 * System.identityHashCode(data) + System.identityHashCode(registries)) + raw.hashCode();
			}
		}

		private static final Map<Key, Optional<?>> VALUES = new LinkedHashMap<>(16, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Key, Optional<?>> eldest) {
				return size() > MAX_ENTRIES;
			}
		};

		@SuppressWarnings("unchecked")
		private static synchronized <T> T get(StackData<T> data, Tag raw, RegistryAccess registries) {
			Optional<?> value = VALUES.get(new Key(data, raw, registries));
			if (value == null) {
				Tag copy = raw.copy(); // the stack's tag may change under the key
				DataResult<T> result = data.codec.parse(RegistryOps.create(NbtOps.INSTANCE, registries), copy);
				value = result.result();
				if (value.isEmpty()) {
					TrimsGalore.LOGGER.warn("Unreadable {} on an item, ignored: {}", data.key,
						result.error().map(DataResult.PartialResult::message).orElse(""));
				}
				VALUES.put(new Key(data, copy, registries), value);
			}
			return (T) value.orElse(null);
		}

		static synchronized void clear() {
			VALUES.clear();
		}

		static synchronized int size() {
			return VALUES.size();
		}
	}
}
