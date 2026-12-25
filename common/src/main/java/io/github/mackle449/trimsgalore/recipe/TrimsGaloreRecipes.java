package io.github.mackle449.trimsgalore.recipe;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class TrimsGaloreRecipes {
	private TrimsGaloreRecipes() {
	}

	/** Registers the recipe serializers; the recipes themselves are enabled by data JSON. */
	public static void register() {
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_dust_trim"), () -> DustTrimRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_dust_trim_any"), () -> DustTrimAnyRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_design_trim"), () -> DesignTrimRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("copy_template"), () -> CopyTemplateRecipe.SERIALIZER);
	}

	/** {@code RecipeSerializer} is an interface on 1.21.11 (26.3 has a record). */
	record Serializer<T extends Recipe<?>>(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) implements RecipeSerializer<T> {
	}
}
