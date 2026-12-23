package io.github.mackle449.trimsgalore.knowledge;

import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.armortrim.TrimPattern;
import org.jspecify.annotations.Nullable;

/**
 * Armor trim template item -> the pattern it records, read from the server's smithing trim recipes (vanilla
 * {@code smithing_trim} and our explicit {@link DustTrimRecipe}), so datapack patterns count too. Rebuilt when the
 * recipe manager changes (a datapack reload replaces it). Also keeps each template's pattern holder and the
 * templates an explicit dust recipe covers, for {@code DustTrimAnyRecipe} (which {@link #build} ignores: no cycle).
 * A template used by two recipes keeps the first by sorted recipe id.
 */
public final class TemplatePatterns {
	private static @Nullable RecipeManager builtFor;
	private static Built built = Built.EMPTY;

	/** One scan of the recipes: pattern ids, pattern holders, and the templates an explicit dust recipe covers. */
	public record Built(Map<Item, ResourceLocation> ids, Map<Item, Holder<TrimPattern>> holders, Set<Item> explicit) {
		static final Built EMPTY = new Built(Map.of(), Map.of(), Set.of());
	}

	private TemplatePatterns() {
	}

	public static void register() {
		Services.SERVER_EVENTS.onDataPackReloadEnd(server -> invalidate());
	}

	private static synchronized void invalidate() {
		builtFor = null;
	}

	/** The mapping for this server's current recipes. */
	public static Map<Item, ResourceLocation> of(MinecraftServer server) {
		return scanned(server).ids();
	}

	/** The full scan for this server's current recipes. */
	public static synchronized Built scanned(MinecraftServer server) {
		RecipeManager recipes = server.getRecipeManager();
		if (recipes != builtFor) {
			built = scan(recipes.getRecipes(), server.registryAccess());
			builtFor = recipes;
		}
		return built;
	}

	/** The last scan {@link #scanned} made (a smithing match always scans first). */
	public static synchronized Built last() {
		return built;
	}

	/** Distinct patterns a template can record (the knowledge cap, 18 for vanilla). */
	public static int total(Map<Item, ResourceLocation> mapping) {
		return new HashSet<>(mapping.values()).size();
	}

	/** Template items of every smithing trim recipe in {@code recipes}; a template used by two patterns keeps the first. */
	public static Map<Item, ResourceLocation> build(Collection<? extends RecipeHolder<?>> recipes, HolderLookup.Provider registries) {
		return scan(recipes, registries).ids();
	}

	private static void record(Item item, Holder<TrimPattern> pattern, Map<Item, ResourceLocation> ids, Map<Item, Holder<TrimPattern>> holders) {
		pattern.unwrapKey().map(ResourceKey::location).ifPresent(id -> {
			if (ids.putIfAbsent(item, id) == null) {
				holders.put(item, pattern);
			}
		});
	}

	static Built scan(Collection<? extends RecipeHolder<?>> recipes, HolderLookup.Provider registries) {
		Map<Item, ResourceLocation> out = new HashMap<>();
		Map<Item, Holder<TrimPattern>> holders = new HashMap<>();
		Set<Item> explicit = new HashSet<>();
		List<RecipeHolder<?>> sorted = new ArrayList<>(recipes);
		sorted.sort(Comparator.comparing(h -> h.id().toString())); // deterministic "first wins"
		for (RecipeHolder<?> holder : sorted) {
			Recipe<?> recipe = holder.value();
			if (recipe instanceof SmithingTrimRecipe trim) {
				// 1.21.1 recipes name no pattern: each template item's pattern is the registry's.
				for (ItemStack template : trim.template.getItems()) {
					TrimPatterns.getFromTemplate(registries, template).ifPresent(p -> record(template.getItem(), p, out, holders));
				}
			} else if (recipe instanceof DustTrimRecipe dust) {
				for (ItemStack template : dust.template().getItems()) {
					explicit.add(template.getItem());
					record(template.getItem(), dust.pattern(), out, holders);
				}
			}
		}
		return new Built(Map.copyOf(out), Map.copyOf(holders), Set.copyOf(explicit));
	}
}
