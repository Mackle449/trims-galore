package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Registration of the style registry and additive lookup. */
public final class TrimStyles {
	private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

	private static volatile HolderLookup.@Nullable Provider registries;

	private TrimStyles() {
	}

	/**
	 * The registries of the running server or joined world. Crafting's {@code assemble}/{@code getRemainingItems}
	 * get no registries, so the style recipe reads the additive styles from here (set on server start and data
	 * reload; the client sets it on join).
	 */
	public static HolderLookup.@Nullable Provider registries() {
		return registries;
	}

	public static void setRegistries(HolderLookup.@Nullable Provider provider) {
		registries = provider;
	}

	/** Registers the synced dynamic registry {@code trimsgalore:trim_style}. */
	public static void register() {
		DynamicRegistries.registerSynced(TrimStyle.KEY, TrimStyle.DIRECT_CODEC);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> registries = server.registryAccess());
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> registries = server.registryAccess());
	}

	/**
	 * The style this item is an additive for. Trim materials never are (materials win), so a datapack cannot turn a
	 * material into an additive. If several styles accept the item, that is a datapack error: it is logged once per
	 * item and the first style by id is used.
	 */
	public static Optional<Holder<TrimStyle>> byAdditive(HolderLookup.Provider registries, ItemStack stack) {
		if (stack.isEmpty() || stack.get(DataComponents.PROVIDES_TRIM_MATERIAL) != null) {
			return Optional.empty();
		}
		Optional<? extends HolderLookup.RegistryLookup<TrimStyle>> lookup = registries.lookup(TrimStyle.KEY);
		if (lookup.isEmpty()) {
			return Optional.empty();
		}
		List<Holder.Reference<TrimStyle>> matches = lookup.get().listElements()
			.filter(h -> h.value().additive().test(stack))
			.sorted(Comparator.comparing(h -> h.key().identifier()))
			.map(h -> (Holder.Reference<TrimStyle>) h)
			.toList();
		if (matches.size() > 1 && WARNED.add(stack.getItem().toString())) {
			TrimsGalore.LOGGER.warn("{} is the additive of {} trim styles ({}); using {}", stack.getItem(), matches.size(),
				matches.stream().map(h -> h.key().identifier().toString()).toList(), matches.getFirst().key().identifier());
		}
		return matches.isEmpty() ? Optional.empty() : Optional.of(matches.getFirst());
	}

	/** Same style by registry key (holders can differ across a datapack reload). */
	public static boolean same(Holder<TrimStyle> a, Holder<TrimStyle> b) {
		return a.unwrapKey().equals(b.unwrapKey());
	}
}
