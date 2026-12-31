package io.github.mackle449.trimsgalore.recipe;

import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.ArmorItem;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import net.minecraft.core.HolderLookup;
import java.util.stream.Stream;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.level.Level;

/**
 * A written trim template at the smithing table: template + trimmable armor + a trim material or trimming dust gives
 * the armor with {@code trimsgalore:trim} whose pattern is {@link PatternSource.Design} of the design's part for the
 * armor's slot (never {@code minecraft:trim}). Vanilla smithing consumes the template slot, so the template is used
 * up. Dust makes the palette and style as in {@link DustTrimRecipe}; a material gives a {@code Ref} palette.
 * It does not match armor whose slot has nothing drawn in the design, or a template without a design.
 */
public class DesignTrimRecipe implements SmithingRecipe {
	public static final MapCodec<DesignTrimRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Ingredient.CODEC.fieldOf("template").forGetter(r -> r.template),
		Ingredient.CODEC.fieldOf("base").forGetter(r -> r.base),
		Ingredient.CODEC.fieldOf("addition").forGetter(r -> r.addition)
	).apply(i, DesignTrimRecipe::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, DesignTrimRecipe> STREAM_CODEC = StreamCodec.composite(
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.template,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.base,
		Ingredient.CONTENTS_STREAM_CODEC, r -> r.addition,
		DesignTrimRecipe::new);

	public static final RecipeSerializer<DesignTrimRecipe> SERIALIZER = new TrimsGaloreRecipes.Serializer<>(MAP_CODEC, STREAM_CODEC);

	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;

	public DesignTrimRecipe(Ingredient template, Ingredient base, Ingredient addition) {
		this.template = template;
		this.base = base;
		this.addition = addition;
	}

	@Override
	public boolean matches(SmithingRecipeInput input, Level level) {
		return TrimsGaloreConfig.allowDrawnTrims() && template.test(input.template()) && base.test(input.base()) && addition.test(input.addition())
			&& trimFor(input, level.registryAccess()).isPresent();
	}

	@Override
	public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
		return trimFor(input, registries).map(trim -> DustTrimRecipe.applyTrim(input.base(), trim)).orElse(ItemStack.EMPTY);
	}

	/** The trim to apply, or empty if the template has no design, the slot has no part, or the addition gives no palette. */
	private static Optional<TrimsGaloreTrim> trimFor(SmithingRecipeInput input, HolderLookup.Provider registries) {
		TrimDesign design = input.template().get(TrimsGaloreComponents.DESIGN.get());
		if (design == null || !(input.base().getItem() instanceof ArmorItem armor)) {
			return Optional.empty();
		}
		EquipmentSlot slot = armor.getEquipmentSlot();
		return design.partFor(slot).flatMap(part -> {
			PatternSource pattern = new PatternSource.Design(part);
			ItemStack addition = input.addition();
			// Dust first: another mod may make every item, dust included, a trim material.
			if (addition.is(TrimsGaloreItems.TRIMMING_DUST.get())) {
				return DustTrimRecipe.dustTrim(addition, pattern);
			}
			return TrimMaterials.getFromIngredient(registries, addition)
				.map(material -> new TrimsGaloreTrim(pattern, new PaletteSource.Ref(PaletteIds.of(material)), Optional.empty()));
		});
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
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	@Override
	public boolean isIncomplete() {
		return Stream.of(template, base, addition).anyMatch(i -> i.getItems().length == 0);
	}

	/** The base as the result: vanilla's demo result needs a vanilla trim material. */
	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries) {
		return Stream.of(base.getItems()).findFirst().orElse(ItemStack.EMPTY);
	}
}
