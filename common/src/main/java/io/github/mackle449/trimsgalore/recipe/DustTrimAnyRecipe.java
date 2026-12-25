package io.github.mackle449.trimsgalore.recipe;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.knowledge.TemplatePatterns;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;

/**
 * Dust on any pattern: one recipe whose template is a tag. The pattern is the one the vanilla
 * {@code SmithingTrimRecipe} with the same template records ({@link TemplatePatterns}), so modded and datapack
 * patterns take dust. A template an explicit {@link DustTrimRecipe} covers is skipped: the pack's JSON wins.
 * The template tag is display/placement only: a template with a smithing trim recipe needs no tag entry. Server only (the client never computes smithing results); the result is {@link DustTrimRecipe#applyDust}.
 */
public class DustTrimAnyRecipe implements SmithingRecipe {
	public static final RecipeSerializer<DustTrimAnyRecipe> SERIALIZER = new TrimsGaloreRecipes.Serializer<>(
		(id, json) -> new DustTrimAnyRecipe(id, TrimsGaloreRecipes.ingredient(json, "template"), TrimsGaloreRecipes.ingredient(json, "base"),
			TrimsGaloreRecipes.ingredient(json, "addition")),
		(id, buf) -> new DustTrimAnyRecipe(id, Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf)),
		(buf, r) -> {
			r.template.toNetwork(buf);
			r.base.toNetwork(buf);
			r.addition.toNetwork(buf);
		});

	private final ResourceLocation id;
	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;

	public DustTrimAnyRecipe(ResourceLocation id, Ingredient template, Ingredient base, Ingredient addition) {
		this.id = id;
		this.template = template;
		this.base = base;
		this.addition = addition;
	}

	@Override
	public boolean matches(Container input, Level level) {
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		TemplatePatterns.Built built = TemplatePatterns.scanned(server);
		Item item = input.getItem(0).getItem();
		Holder<TrimPattern> pattern = built.holders().get(item);
		return pattern != null && !built.explicit().contains(item)
			&& (TrimsGaloreConfig.moddedPatternsTakeDust()
				|| pattern.unwrapKey().orElseThrow().location().getNamespace().equals("minecraft"))
			&& base.test(input.getItem(1)) && addition.test(input.getItem(2));
	}

	@Override
	public ItemStack assemble(Container input, RegistryAccess registries) {
		Holder<TrimPattern> pattern = TemplatePatterns.last().holders().get(input.getItem(0).getItem()); // matches ran first
		return pattern == null ? ItemStack.EMPTY : DustTrimRecipe.applyDust(input.getItem(1), input.getItem(2), pattern);
	}

	@Override
	public boolean isTemplateIngredient(ItemStack stack) {
		return template.test(stack);
	}

	@Override
	public boolean isBaseIngredient(ItemStack stack) {
		return base.test(stack);
	}

	@Override
	public boolean isAdditionIngredient(ItemStack stack) {
		return addition.test(stack);
	}

	@Override
	public ResourceLocation getId() {
		return id;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	@Override
	public boolean isIncomplete() {
		return Stream.of(template, base, addition).anyMatch(i -> i.getItems().length == 0);
	}

	/** The base as the result: vanilla's demo result needs a vanilla trim material. */
	@Override
	public ItemStack getResultItem(RegistryAccess registries) {
		return Stream.of(base.getItems()).findFirst().orElse(ItemStack.EMPTY);
	}
}
