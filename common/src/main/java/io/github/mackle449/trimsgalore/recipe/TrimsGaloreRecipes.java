package io.github.mackle449.trimsgalore.recipe;

import com.google.gson.JsonObject;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class TrimsGaloreRecipes {
	/** Our smithing recipes' serializer: its three methods as lambdas. */
	record Serializer<T extends Recipe<?>>(BiFunction<ResourceLocation, JsonObject, T> json,
			BiFunction<ResourceLocation, FriendlyByteBuf, T> network, BiConsumer<FriendlyByteBuf, T> write) implements RecipeSerializer<T> {
		@Override
		public T fromJson(ResourceLocation id, JsonObject object) {
			return json.apply(id, object);
		}

		@Override
		public T fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
			return network.apply(id, buf);
		}

		@Override
		public void toNetwork(FriendlyByteBuf buf, T recipe) {
			write.accept(buf, recipe);
		}
	}

	static Ingredient ingredient(JsonObject json, String field) {
		return Ingredient.fromJson(GsonHelper.getNonNull(json, field));
	}

	private TrimsGaloreRecipes() {
	}

	/** Registers the recipe serializers; the recipes themselves are enabled by data JSON. */
	public static void register() {
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_dust_trim"), () -> DustTrimRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_dust_trim_any"), () -> DustTrimAnyRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_design_trim"), () -> DesignTrimRecipe.SERIALIZER);
		Services.REGISTRATION.register(Registries.RECIPE_SERIALIZER, TrimsGalore.id("copy_template"), () -> CopyTemplateRecipe.SERIALIZER);
	}
}
