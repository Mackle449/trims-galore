package io.github.mackle449.trimsgalore.knowledge;

import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.recipe.DustTrimRecipe;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.minecraft.world.item.equipment.trim.TrimPattern;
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
	public record Built(Map<Item, Identifier> ids, Map<Item, Holder<TrimPattern>> holders, Set<Item> explicit) {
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
	public static Map<Item, Identifier> of(MinecraftServer server) {
		return scanned(server).ids();
	}

	/** The full scan for this server's current recipes. */
	public static synchronized Built scanned(MinecraftServer server) {
		RecipeManager recipes = server.getRecipeManager();
		if (recipes != builtFor) {
			built = scan(recipes.getRecipes());
			builtFor = recipes;
		}
		return built;
	}

	/** The last scan {@link #scanned} made (a smithing match always scans first). */
	public static synchronized Built last() {
		return built;
	}

	/** Distinct patterns a template can record (the knowledge cap, 18 for vanilla). */
	public static int total(Map<Item, Identifier> mapping) {
		return new HashSet<>(mapping.values()).size();
	}

	/** Template items of every smithing trim recipe in {@code recipes}; a template used by two patterns keeps the first. */
	public static Map<Item, Identifier> build(Collection<? extends RecipeHolder<?>> recipes) {
		return scan(recipes).ids();
	}

	static Built scan(Collection<? extends RecipeHolder<?>> recipes) {
		Map<Item, Identifier> out = new HashMap<>();
		Map<Item, Holder<TrimPattern>> holders = new HashMap<>();
		Set<Item> explicit = new HashSet<>();
		List<RecipeHolder<?>> sorted = new ArrayList<>(recipes);
		sorted.sort(Comparator.comparing(h -> h.id().identifier().toString())); // deterministic "first wins"
		for (RecipeHolder<?> holder : sorted) {
			Recipe<?> recipe = holder.value();
			Optional<Ingredient> template;
			Holder<TrimPattern> pattern;
			if (recipe instanceof SmithingTrimRecipe trim) {
				template = trim.templateIngredient();
				pattern = trim.pattern; // widened by trimsgalore.accesswidener (no getter)
			} else if (recipe instanceof DustTrimRecipe dust) {
				template = dust.templateIngredient();
				pattern = dust.pattern();
				template.ifPresent(t -> t.items().forEach(item -> explicit.add(item.value())));
			} else {
				continue;
			}
			Optional<Identifier> id = pattern.unwrapKey().map(ResourceKey::identifier);
			if (template.isEmpty() || id.isEmpty()) {
				continue;
			}
			template.get().items().forEach(item -> {
				if (out.putIfAbsent(item.value(), id.get()) == null) {
					holders.put(item.value(), pattern);
				}
			});
		}
		return new Built(Map.copyOf(out), Map.copyOf(holders), Set.copyOf(explicit));
	}
}
