package io.github.mackle449.trimsgalore.recipe;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.trim.PaletteIds;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.level.Level;

/**
 * A written trim template at the smithing table: template + trimmable armor + a trim material or trimming dust gives
 * the armor with {@code trimsgalore:trim} whose pattern is {@link PatternSource.Design} of the design's part for the
 * armor's slot (never {@code minecraft:trim}). Vanilla smithing consumes the template slot, so the template is used
 * up. Dust makes the palette and style as in {@link DustTrimRecipe}; a material gives a {@code Ref} palette.
 * It does not match armor whose slot has nothing drawn in the design, or a template without a design.
 */
public class DesignTrimRecipe implements SmithingRecipe {
	public static final RecipeSerializer<DesignTrimRecipe> SERIALIZER = new TrimsGaloreRecipes.Serializer<>(
		(id, json) -> new DesignTrimRecipe(id, TrimsGaloreRecipes.ingredient(json, "template"), TrimsGaloreRecipes.ingredient(json, "base"),
			TrimsGaloreRecipes.ingredient(json, "addition")),
		(id, buf) -> new DesignTrimRecipe(id, Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf), Ingredient.fromNetwork(buf)),
		(buf, r) -> {
			r.template.toNetwork(buf);
			r.base.toNetwork(buf);
			r.addition.toNetwork(buf);
		});

	private final ResourceLocation id;
	private final Ingredient template;
	private final Ingredient base;
	private final Ingredient addition;

	public DesignTrimRecipe(ResourceLocation id, Ingredient template, Ingredient base, Ingredient addition) {
		this.id = id;
		this.template = template;
		this.base = base;
		this.addition = addition;
	}

	@Override
	public boolean matches(Container input, Level level) {
		return TrimsGaloreConfig.allowDrawnTrims() && template.test(input.getItem(0)) && base.test(input.getItem(1)) && addition.test(input.getItem(2))
			&& trimFor(input, level.registryAccess()).isPresent();
	}

	@Override
	public ItemStack assemble(Container input, RegistryAccess registries) {
		return trimFor(input, registries).map(trim -> DustTrimRecipe.applyTrim(input.getItem(1), trim)).orElse(ItemStack.EMPTY);
	}

	/** The trim to apply, or empty if the template has no design, the slot has no part, or the addition gives no palette. */
	private static Optional<TrimsGaloreTrim> trimFor(Container input, RegistryAccess registries) {
		TrimDesign design = TrimsGaloreComponents.DESIGN.get(input.getItem(0));
		if (design == null || !(input.getItem(1).getItem() instanceof ArmorItem armor)) {
			return Optional.empty();
		}
		EquipmentSlot slot = armor.getEquipmentSlot();
		return design.partFor(slot).flatMap(part -> {
			PatternSource pattern = new PatternSource.Design(part);
			ItemStack addition = input.getItem(2);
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
