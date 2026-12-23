package io.github.mackle449.trimsgalore.client.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.Collections;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JeiRecipesTest {
	private static List<Holder<TrimStyle>> styles;

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		MappedRegistry<TrimStyle> registry = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		styles = List.of(
			Registry.registerForHolder(registry, TrimsGalore.id("magmatic"),
				new TrimStyle(Ingredient.of(Items.MAGMA_CREAM), new StyleEffect.Magmatic(), Component.literal("Magmatic"), true)),
			Registry.registerForHolder(registry, TrimsGalore.id("twinkling"),
				new TrimStyle(Ingredient.of(Items.AMETHYST_SHARD), new StyleEffect.Twinkling(), Component.literal("Twinkling"), false)));
		registry.freeze();
	}

	private static PigmentTable pigments() {
		return PigmentTable.of(List.of(new Pigment(Identifier.withDefaultNamespace("gold"),
			Collections.nCopies(8, new Pigment.Lab(0.5f, 0, 0)))));
	}

	@Test
	void listsFromTheRules() {
		assertEquals(1, JeiRecipes.grinding(pigments()).size());
		assertEquals(3, JeiRecipes.styling(pigments(), styles).size()); // two styles + glow ink sac
		assertEquals(1, JeiRecipes.special(styles).size()); // only the special style
	}

	@Test
	void designAddsAShard() {
		assertEquals(List.of(1, 2, 1), JeiRecipes.shards(new ShardRules(1, 1, 1)).stream().map(JeiRecipes.Shards::count).toList());
	}

	@Test
	void emptyWithEmptyTables() {
		assertTrue(JeiRecipes.grinding(PigmentTable.EMPTY).isEmpty());
		assertTrue(JeiRecipes.styling(PigmentTable.EMPTY, styles).isEmpty());
		assertTrue(JeiRecipes.special(List.of()).isEmpty());
		assertTrue(JeiRecipes.shards(new ShardRules(0, 0, 0)).isEmpty());
	}
}
