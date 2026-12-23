package io.github.mackle449.trimsgalore.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.knowledge.TemplatePatterns;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleSmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.level.Level;

/**
 * Dust on any pattern: one recipe whose template is a tag. The pattern is the one the vanilla
 * {@code SmithingTrimRecipe} with the same template records ({@link TemplatePatterns}), so modded and datapack
 * patterns take dust. A template an explicit {@link DustTrimRecipe} covers is skipped: the pack's JSON wins.
 * The template tag is display/placement only: a template with a smithing trim recipe needs no tag entry. Server only (the client never computes smithing results); the result is {@link DustTrimRecipe#applyDust}.
 */
public class DustTrimAnyRecipe extends SimpleSmithingRecipe {
	public static final MapCodec<DustTrimAnyRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
		Ingredient.CODEC.fieldOf("template").forGetter(r -> r.template),
		Ingredient.CODEC.fieldOf("base").forGetter(r -> r.base),
		Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.addition)
	).apply(i, DustTrimAnyRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, DustTrimAnyRecipe> STREAM_CODEC = StreamCodec.composite(
		Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.template,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.base,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.addition,
		DustTrimAnyRecipe::new);

	public static final RecipeSerializer<DustTrimAnyRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;

	public DustTrimAnyRecipe(Recipe.CommonInfo commonInfo, Ingredient template, Ingredient base, Ingredient addition) {
		super(commonInfo);
		this.template = template;
		this.base = base;
		this.addition = addition;
	}

	@Override
	public boolean matches(SmithingRecipeInput input, Level level) {
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		TemplatePatterns.Built built = TemplatePatterns.scanned(server);
		Item item = input.template().getItem();
		Holder<TrimPattern> pattern = built.holders().get(item);
		return pattern != null && !built.explicit().contains(item)
			&& (TrimsGaloreConfig.moddedPatternsTakeDust()
				|| pattern.unwrapKey().orElseThrow().identifier().getNamespace().equals("minecraft"))
			&& base.test(input.base()) && addition.test(input.addition());
	}

	@Override
	public ItemStack assemble(SmithingRecipeInput input) {
		Holder<TrimPattern> pattern = TemplatePatterns.last().holders().get(input.template().getItem()); // matches ran first
		return pattern == null ? ItemStack.EMPTY : DustTrimRecipe.applyDust(input.base(), input.addition(), pattern);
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
	public RecipeSerializer<DustTrimAnyRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	protected PlacementInfo createPlacementInfo() {
		return PlacementInfo.create(List.of(template, base, addition));
	}

	/** Like {@link DustTrimRecipe#display}: the base as the result; the template slot shows the tag. */
	@Override
	public List<RecipeDisplay> display() {
		return List.of(new SmithingRecipeDisplay(
			template.display(), base.display(), addition.display(),
			base.display(), new SlotDisplay.ItemSlotDisplay(Items.SMITHING_TABLE)));
	}
}
