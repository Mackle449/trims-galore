package io.github.mackle449.trimsgalore.mortar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Lifecycle;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Part;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Product;
import io.github.mackle449.trimsgalore.mortar.MortarRules.Result;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The mortar's contents -> result rules: each recipe, each refusal, and the knowledge gate. */
class MortarRulesTest {
	private static Holder<TrimStyle> magmatic; // special-capable
	private static Holder<TrimStyle> twinkling; // not special
	private static final KnowledgeLevels LEVELS = new KnowledgeLevels(Map.of(),
		Map.of(TrimsGalore.id("magmatic"), 10), Optional.of(2), Optional.of(3), Map.of());

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		MappedRegistry<TrimStyle> registry = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		magmatic = Registry.registerForHolder(registry, TrimsGalore.id("magmatic"),
			new TrimStyle(Ingredient.of(Items.MAGMA_CREAM), new StyleEffect.Magmatic(), Component.literal("Magmatic"), true));
		twinkling = Registry.registerForHolder(registry, TrimsGalore.id("twinkling"),
			new TrimStyle(Ingredient.of(Items.AMETHYST_SHARD), new StyleEffect.Twinkling(), Component.literal("Twinkling"), false));
		registry.freeze(); // binds the holders' values
	}

	private static Part material(ResourceKey<TrimMaterial> material) {
		return new Part.Material(material);
	}

	private static Part.Dust dust(ResourceKey<TrimMaterial> material, Holder<TrimStyle> style, boolean glow) {
		return new Part.Dust(DustComposition.of(material), Optional.ofNullable(style), glow, false);
	}

	private static Part.Dust special(Holder<TrimStyle> style) {
		return new Part.Dust(null, Optional.of(style), false, false);
	}

	private static final Part.Dust TUNED = new Part.Dust(null, Optional.empty(), false, true);
	private static final Part GEM = new Part.Gem();
	private static final Part SAC = new Part.GlowInk();

	private static Part additive(Holder<TrimStyle> style) {
		return new Part.Additive(style);
	}

	private static Product ok(Part... parts) {
		return assertInstanceOf(Result.Ok.class, MortarRules.grind(List.of(parts))).product();
	}

	private static String refusal(Part... parts) {
		return assertInstanceOf(Result.Refused.class, MortarRules.grind(List.of(parts))).key();
	}

	@Test
	void blendMakesOneDustPerPart() {
		Product p = ok(material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.DIAMOND));
		assertEquals(4, p.count());
		assertEquals(630, p.composition().weights().get(TrimMaterials.GOLD));
		assertEquals(210, p.composition().weights().get(TrimMaterials.DIAMOND));
		assertTrue(p.style().isEmpty());
		assertFalse(p.glow());
		assertEquals(8, ok(material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.GOLD),
			material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.GOLD), material(TrimMaterials.GOLD)).count());
	}

	@Test
	void styledDustOnlyBlendsWithTheSameStyle() {
		Product same = ok(dust(TrimMaterials.GOLD, magmatic, true), dust(TrimMaterials.DIAMOND, magmatic, true));
		assertEquals(Optional.of(magmatic), same.style());
		assertTrue(same.glow());
		assertFalse(ok(dust(TrimMaterials.GOLD, magmatic, true), dust(TrimMaterials.DIAMOND, magmatic, false)).glow());
		assertEquals(MortarRules.STYLED_RECOLOR, refusal(dust(TrimMaterials.GOLD, magmatic, false), material(TrimMaterials.DIAMOND)));
		assertEquals(MortarRules.STYLED_RECOLOR, refusal(dust(TrimMaterials.GOLD, magmatic, false), dust(TrimMaterials.DIAMOND, null, false)));
		assertEquals(MortarRules.STYLED_RECOLOR, refusal(dust(TrimMaterials.GOLD, magmatic, false), dust(TrimMaterials.DIAMOND, twinkling, false)));
	}

	@Test
	void glowIsNotAStyleForBlending() {
		Product p = ok(dust(TrimMaterials.GOLD, null, true), dust(TrimMaterials.DIAMOND, null, true));
		assertTrue(p.style().isEmpty());
		assertTrue(p.glow());
		Product mixed = ok(dust(TrimMaterials.GOLD, null, true), dust(TrimMaterials.DIAMOND, null, false), material(TrimMaterials.IRON));
		assertTrue(mixed.style().isEmpty());
		assertFalse(mixed.glow());
	}

	@Test
	void styleReplacesTheStyleAndKeepsCompositionAndGlow() {
		Product p = ok(dust(TrimMaterials.GOLD, twinkling, true), additive(magmatic));
		assertEquals(1, p.count());
		assertEquals(DustComposition.of(TrimMaterials.GOLD), p.composition());
		assertEquals(Optional.of(magmatic), p.style());
		assertTrue(p.glow());
	}

	@Test
	void restylingSpecialDustCostsAGemAndNeedsASpecialStyle() {
		Product p = ok(special(slimeSpecial()), additive(magmatic), GEM);
		assertNull(p.composition());
		assertEquals(Optional.of(magmatic), p.style());
		assertEquals(MortarRules.SPECIAL_GEM, refusal(special(magmatic), additive(magmatic)));
		assertEquals(MortarRules.SPECIAL_STYLE, refusal(special(magmatic), additive(twinkling), GEM));
	}

	/** A second special-capable style, so a special dust can be restyled to magmatic. */
	private static Holder<TrimStyle> slimeSpecial() {
		return Holder.direct(new TrimStyle(Ingredient.of(Items.SLIME_BALL), new StyleEffect.Slime(), Component.literal("Slime"), true));
	}

	@Test
	void glowLightsTheSameDust() {
		Product p = ok(dust(TrimMaterials.EMERALD, magmatic, false), SAC);
		assertEquals(1, p.count());
		assertEquals(DustComposition.of(TrimMaterials.EMERALD), p.composition());
		assertEquals(Optional.of(magmatic), p.style());
		assertTrue(p.glow());
		assertTrue(ok(special(magmatic), SAC).glow()); // special dust can glow too
	}

	@Test
	void gemWashesStyledColoredDustIntoSpecialDust() {
		Product p = ok(dust(TrimMaterials.DIAMOND, magmatic, true), GEM);
		assertNull(p.composition());
		assertEquals(Optional.of(magmatic), p.style());
		assertTrue(p.glow());
	}

	@Test
	void eachRefusalSaysWhy() {
		assertEquals(MortarRules.EMPTY, refusal());
		assertEquals(MortarRules.CANNOT_GRIND, refusal(material(TrimMaterials.GOLD), new Part.Other(Component.literal("Stick"))));
		assertEquals(MortarRules.STYLE_EXACT, refusal(material(TrimMaterials.GOLD), additive(magmatic)));
		assertEquals(MortarRules.STYLE_EXACT, refusal(dust(TrimMaterials.GOLD, null, false), dust(TrimMaterials.GOLD, null, false), additive(magmatic)));
		assertEquals(MortarRules.STYLE_EXACT, refusal(dust(TrimMaterials.GOLD, null, false), additive(magmatic), additive(twinkling)));
		assertEquals(MortarRules.STYLE_EXACT, refusal(dust(TrimMaterials.GOLD, null, false), additive(magmatic), GEM));
		assertEquals(MortarRules.SAME_STYLE, refusal(dust(TrimMaterials.GOLD, magmatic, false), additive(magmatic)));
		assertEquals(MortarRules.GLOW_EXACT, refusal(SAC));
		assertEquals(MortarRules.GLOW_EXACT, refusal(dust(TrimMaterials.GOLD, null, false), SAC, SAC));
		assertEquals(MortarRules.GLOW_EXACT, refusal(dust(TrimMaterials.GOLD, null, false), SAC, additive(magmatic)));
		assertEquals(MortarRules.ALREADY_GLOWS, refusal(dust(TrimMaterials.GOLD, null, true), SAC));
		assertEquals(MortarRules.GEM_EXACT, refusal(GEM));
		assertEquals(MortarRules.GEM_EXACT, refusal(dust(TrimMaterials.GOLD, magmatic, false), GEM, GEM));
		assertEquals(MortarRules.GEM_STYLE, refusal(dust(TrimMaterials.GOLD, null, false), GEM));
		assertEquals(MortarRules.GEM_STYLE, refusal(dust(TrimMaterials.GOLD, twinkling, false), GEM));
		assertEquals(MortarRules.GEM_STYLE, refusal(special(magmatic), GEM));
		assertEquals(MortarRules.SPECIAL_BLEND, refusal(special(magmatic), material(TrimMaterials.GOLD)));
		for (Part[] tuned : List.of(new Part[] {TUNED}, new Part[] {TUNED, SAC}, new Part[] {TUNED, additive(magmatic)}, new Part[] {TUNED, GEM})) {
			assertEquals(MortarRules.TUNED, refusal(tuned));
		}
	}

	@Test
	void knowledgeGatesTheResultsStyleGlowAndSpecial() {
		List<Part> styling = List.of(dust(TrimMaterials.GOLD, null, false), additive(magmatic));
		Result refused = MortarRules.grind(styling, LEVELS, 9);
		assertEquals(MortarRules.KNOWLEDGE, assertInstanceOf(Result.Refused.class, refused).key());
		assertEquals(List.of(10), ((Result.Refused) refused).args());
		assertInstanceOf(Result.Ok.class, MortarRules.grind(styling, LEVELS, 10));
		assertInstanceOf(Result.Refused.class, MortarRules.grind(List.of(dust(TrimMaterials.GOLD, null, false), SAC), LEVELS, 1));
		assertInstanceOf(Result.Ok.class, MortarRules.grind(List.of(dust(TrimMaterials.GOLD, null, false), SAC), LEVELS, 2));
		List<Part> gem = List.of(dust(TrimMaterials.GOLD, slimeSpecial(), false), GEM); // unkeyed style: level 0
		assertEquals(List.of(3), assertInstanceOf(Result.Refused.class, MortarRules.grind(gem, LEVELS, 2)).args());
		assertInstanceOf(Result.Ok.class, MortarRules.grind(List.of(material(TrimMaterials.GOLD)), LEVELS, 0));
		// A refusal of the contents wins over knowledge (nothing to gate).
		assertEquals(MortarRules.EMPTY, assertInstanceOf(Result.Refused.class, MortarRules.grind(List.of(), LEVELS, 0)).key());
	}

	@Test
	void stepsAreTwoPerItem() {
		assertEquals(16, MortarRules.steps(MortarRules.CAPACITY));
		assertEquals(2, MortarRules.steps(1));
	}
}
