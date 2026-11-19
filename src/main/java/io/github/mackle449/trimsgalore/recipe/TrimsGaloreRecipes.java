package io.github.mackle449.trimsgalore.recipe;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class TrimsGaloreRecipes {
	private TrimsGaloreRecipes() {
	}

	/** Registers the recipe serializers; the recipes themselves are enabled by data JSON. */
	public static void register() {
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("mortar_blend"), MortarBlendRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("style_dust"), StyleDustRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("uncolored_dust"), UncoloredDustRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("glow_dust"), GlowDustRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_dust_trim"), DustTrimRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("smithing_design_trim"), DesignTrimRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("copy_written_template"), CopyWrittenTemplateRecipe.SERIALIZER);
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id("trimming_journal"), TrimmingJournalRecipe.SERIALIZER);
	}
}
