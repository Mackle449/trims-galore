package io.github.mackle449.trimsgalore.recipe;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;

/**
 * Trimming dust as the trim material at the smithing table: the same shape as vanilla {@code SmithingTrimRecipe}
 * (template, base, addition, pattern). The result carries {@code trimsgalore:trim} with a Blend palette of the
 * dust's composition (tuned dust: its own colors and settings) and never {@code minecraft:trim}.
 */
public class DustTrimRecipe implements SmithingRecipe {
	public static final RecipeSerializer<DustTrimRecipe> SERIALIZER = new TrimsGaloreRecipes.Serializer<>(
		(id, json) -> new DustTrimRecipe(id, TrimsGaloreRecipes.ingredient(json, "template"), TrimsGaloreRecipes.ingredient(json, "base"),
			TrimsGaloreRecipes.ingredient(json, "addition"),
			ResourceKey.create(Registries.TRIM_PATTERN, new ResourceLocation(GsonHelper.getAsString(json, "pattern")))),
		(id, buf) -> new DustTrimRecipe(id, Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf),
			buf.readResourceKey(Registries.TRIM_PATTERN)),
		(buf, r) -> {
			r.template.toNetwork(buf);
			r.base.toNetwork(buf);
			r.addition.toNetwork(buf);
			buf.writeResourceKey(r.pattern);
		});

	private final ResourceLocation id;
	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;
	private final ResourceKey<TrimPattern> pattern;

	public DustTrimRecipe(ResourceLocation id, Ingredient template, Ingredient base, Ingredient addition,
			ResourceKey<TrimPattern> pattern) {
		this.id = id;
		this.template = template;
		this.base = base;
		this.addition = addition;
		this.pattern = pattern;
	}

	@Override
	public boolean matches(Container input, Level level) {
		return template.test(input.getItem(0)) && base.test(input.getItem(1)) && addition.test(input.getItem(2))
			&& pattern(level.registryAccess()).isPresent();
	}

	@Override
	public ItemStack assemble(Container input, RegistryAccess registries) {
		return pattern(registries).map(p -> applyDust(input.getItem(1), input.getItem(2), p)).orElse(ItemStack.EMPTY);
	}

	/** EMPTY if the dust has neither a composition nor its own colors, or the base already carries this exact pattern, composition and style. */
	public static ItemStack applyDust(ItemStack base, ItemStack dust, Holder<TrimPattern> pattern) {
		return dustTrim(dust, new PatternSource.Vanilla(pattern)).map(trim -> applyTrim(base, trim)).orElse(ItemStack.EMPTY);
	}

	/** The trim this dust makes with {@code pattern}: its own colors (tuned dust) or its composition as a Blend palette, and its style; empty if it has neither. */
	public static Optional<TrimsGaloreTrim> dustTrim(ItemStack dust, PatternSource pattern) {
		DustComposition composition = TrimsGaloreComponents.DUST.get(dust);
		TrimStyleComponent component = TrimsGaloreComponents.STYLE.get(dust);
		Optional<Holder<TrimStyle>> style = component == null ? Optional.empty() : component.style();
		boolean glow = component != null && component.glow() && TrimsGaloreConfig.allowGlow();
		TunedDust tuned = TrimsGaloreComponents.TUNED.get(dust);
		if (tuned != null && tuned.palette().isPresent()) { // tuned dust: its own colors and advanced settings
			return Optional.of(new TrimsGaloreTrim(pattern, new PaletteSource.Colors(tuned.palette().get()), style, glow, tuned.params()).sanitized());
		}
		if (composition == null) {
			return Optional.empty();
		}
		return Optional.of(new TrimsGaloreTrim(pattern, new PaletteSource.Blend(composition), style, glow)); // style and glow both copy from the dust
	}

	/** A one-item copy of {@code base} wearing {@code trim} (never {@code minecraft:trim}); EMPTY if it already has exactly this trim. */
	public static ItemStack applyTrim(ItemStack base, TrimsGaloreTrim trim) {
		if (trim.equals(TrimsGaloreComponents.TRIM.get(base))) {
			return ItemStack.EMPTY;
		}
		ItemStack result = base.copyWithCount(1);
		TrimsGaloreComponents.TRIM.set(result, trim);
		result.removeTagKey(ArmorTrim.TAG_TRIM_ID); // vanilla's trim; all other NBT stays
		return result;
	}

	public Ingredient template() {
		return template;
	}

	/** The pattern the recipe names; empty if no pack registers it (the recipe then never matches). */
	public Optional<Holder<TrimPattern>> pattern(RegistryAccess registries) {
		return registries.registryOrThrow(Registries.TRIM_PATTERN).getHolder(pattern).map(h -> h);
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
