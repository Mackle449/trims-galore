package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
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
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleSmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * Trimming dust as the trim material at the smithing table: the same shape as vanilla {@code SmithingTrimRecipe}
 * (template, base, addition, pattern). The result carries {@code trimsgalore:trim} with a Blend palette of the
 * dust's composition (tuned dust: its own colors and settings). With a vanilla pattern it also carries {@code minecraft:trim}: that pattern
 * and the {@link #STAND_IN} material, so mods that read only the vanilla component (TrimsEffects) see the trim.
 */
public class DustTrimRecipe extends SimpleSmithingRecipe {
	public static final MapCodec<DustTrimRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
		Ingredient.CODEC.fieldOf("template").forGetter(r -> r.template),
		Ingredient.CODEC.fieldOf("base").forGetter(r -> r.base),
		Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.addition),
		TrimPattern.CODEC.fieldOf("pattern").forGetter(r -> r.pattern)
	).apply(i, DustTrimRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, DustTrimRecipe> STREAM_CODEC = StreamCodec.composite(
		Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.template,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.base,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.addition,
		TrimPattern.STREAM_CODEC, r -> r.pattern,
		DustTrimRecipe::new);

	public static final RecipeSerializer<DustTrimRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	/**
	 * The material of every dust trim's {@code minecraft:trim}, saved on items (never rename). Our own and registered:
	 * mods call {@code getKey().orElseThrow()} on it, and a real material would make vanilla refuse that re-trim.
	 */
	public static final ResourceKey<TrimMaterial> STAND_IN = ResourceKey.create(Registries.TRIM_MATERIAL, TrimsGalore.id("dust"));

	/** The running server's {@link #STAND_IN}; null without one (a remote server's client). */
	private static volatile Holder<TrimMaterial> standIn;

	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;
	private final Holder<TrimPattern> pattern;

	public DustTrimRecipe(Recipe.CommonInfo commonInfo, Ingredient template, Ingredient base, Ingredient addition,
			Holder<TrimPattern> pattern) {
		super(commonInfo);
		this.template = template;
		this.base = base;
		this.addition = addition;
		this.pattern = pattern;
	}

	@Override
	public ItemStack assemble(SmithingRecipeInput input) {
		return applyDust(input.base(), input.addition(), pattern);
	}

	/** EMPTY if the dust has neither a composition nor its own colors, or the base already carries this exact pattern, composition and style. */
	public static ItemStack applyDust(ItemStack base, ItemStack dust, Holder<TrimPattern> pattern) {
		return dustTrim(dust, new PatternSource.Vanilla(pattern)).map(trim -> applyTrim(base, trim)).orElse(ItemStack.EMPTY);
	}

	/** The trim this dust makes with {@code pattern}: its own colors (tuned dust) or its composition as a Blend palette, and its style; empty if it has neither. */
	public static Optional<TrimsGaloreTrim> dustTrim(ItemStack dust, PatternSource pattern) {
		DustComposition composition = dust.get(TrimsGaloreComponents.DUST.get());
		TrimStyleComponent component = dust.get(TrimsGaloreComponents.STYLE.get());
		Optional<Holder<TrimStyle>> style = component == null ? Optional.empty() : component.style();
		boolean glow = component != null && component.glow() && TrimsGaloreConfig.allowGlow();
		TunedDust tuned = dust.get(TrimsGaloreComponents.TUNED.get());
		if (tuned != null && tuned.palette().isPresent()) { // tuned dust: its own colors and advanced settings
			return Optional.of(new TrimsGaloreTrim(pattern, new PaletteSource.Colors(tuned.palette().get()), style, glow, tuned.params()).sanitized());
		}
		if (composition == null) {
			return Optional.empty();
		}
		return Optional.of(new TrimsGaloreTrim(pattern, new PaletteSource.Blend(composition), style, glow)); // style and glow both copy from the dust
	}

	/** Caches the stand-in of a starting server. */
	public static void serverStarted(MinecraftServer server) {
		standIn = server.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).get(STAND_IN).orElse(null);
		if (standIn == null) {
			TrimsGalore.LOGGER.error("Trim material {} is missing: dust trims get no minecraft:trim", STAND_IN.identifier());
		}
	}

	/** Forgets the stand-in, so it never reaches the next world. */
	public static void serverStopped(MinecraftServer server) {
		standIn = null;
	}

	/**
	 * Sets or clears {@code minecraft:trim} to fit the stack's {@code trimsgalore:trim}: the same vanilla pattern in the
	 * stand-in material; none for a drawn design. A stack without our component is left alone.
	 */
	public static void syncVanillaTrim(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM.get());
		if (ours == null) {
			return;
		}
		Holder<TrimMaterial> material = standIn;
		ArmorTrim expected = material != null && ours.pattern() instanceof PatternSource.Vanilla vanilla
			? new ArmorTrim(material, vanilla.pattern()) : null;
		if (!Objects.equals(expected, stack.get(DataComponents.TRIM))) {
			stack.set(DataComponents.TRIM, expected); // null removes
		}
	}

	/** A one-item copy of {@code base} wearing {@code trim}; EMPTY if it already has exactly this trim (ours is compared, not vanilla's). */
	public static ItemStack applyTrim(ItemStack base, TrimsGaloreTrim trim) {
		if (trim.equals(base.get(TrimsGaloreComponents.TRIM.get()))) {
			return ItemStack.EMPTY;
		}
		ItemStack result = base.copyWithCount(1);
		result.set(TrimsGaloreComponents.TRIM.get(), trim);
		syncVanillaTrim(result);
		return result;
	}

	public Holder<TrimPattern> pattern() {
		return pattern;
	}

	@Override
	public Optional<Ingredient> templateIngredient() {
		return Optional.of(template);
	}

	@Override
	public Ingredient baseIngredient() {
		return base;
	}

	@Override
	public Optional<Ingredient> additionIngredient() {
		return Optional.of(addition);
	}

	@Override
	public RecipeSerializer<DustTrimRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	protected PlacementInfo createPlacementInfo() {
		return PlacementInfo.create(List.of(template, base, addition));
	}

	/** The recipe book shows the base as the result: vanilla's demo slot needs a vanilla trim material. */
	@Override
	public List<RecipeDisplay> display() {
		return List.of(new SmithingRecipeDisplay(
			template.display(), base.display(), addition.display(),
			base.display(), new SlotDisplay.ItemSlotDisplay(Items.SMITHING_TABLE)));
	}
}
