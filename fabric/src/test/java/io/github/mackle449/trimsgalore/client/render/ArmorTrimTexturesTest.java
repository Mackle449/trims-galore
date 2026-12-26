package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTestPalettes;
import java.util.Optional;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

class ArmorTrimTexturesTest {
	private static Identifier handle(String name) {
		return Identifier.withDefaultNamespace(name);
	}

	@Test
	void baseTextureMatchesVanillaFormula() {
		Identifier coast = Identifier.withDefaultNamespace("coast");
		for (EquipmentClientInfo.LayerType type : EquipmentClientInfo.LayerType.values()) {
			assertEquals(coast.withPath(p -> type.trimAssetPrefix() + "/" + p),
				ArmorTrimTextures.baseTexture(coast, type.trimAssetPrefix()));
		}
		assertEquals(Identifier.withDefaultNamespace("trims/entity/humanoid/coast"),
			ArmorTrimTextures.baseTexture(coast, "trims/entity/humanoid"));
	}

	@Test
	void refUsesRefLookupAndColorsUsesColorsLookup() {
		var viaRef = handle("ref");
		var viaColors = handle("colors");
		var fallback = handle("fallback");
		Identifier gold = Identifier.withDefaultNamespace("trim/gold");
		TrimPalette golden = TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8);

		// A Ref's colors come from the ref lookup, then its texture from the colors lookup, as any palette's.
		assertSame(viaRef, ArmorTrimTextures.select(new PaletteSource.Ref(gold),
			id -> id.equals(gold) ? Optional.of(golden) : Optional.empty(),
			p -> Optional.of(p.equals(golden) ? viaRef : viaColors), c -> Optional.empty(), () -> fallback));
		assertSame(viaColors, ArmorTrimTextures.select(new PaletteSource.Colors(TrimsGaloreTestPalettes.HOT_PINK),
			id -> Optional.of(golden),
			p -> p.equals(TrimsGaloreTestPalettes.HOT_PINK) ? Optional.of(viaColors) : Optional.empty(),
			c -> Optional.empty(), () -> fallback));
	}

	@Test
	void emptyColorsResultFallsBack() {
		var fallback = handle("fallback");
		assertSame(fallback, ArmorTrimTextures.select(new PaletteSource.Colors(TrimsGaloreTestPalettes.HOT_PINK),
			id -> Optional.empty(), p -> Optional.empty(), c -> Optional.empty(), () -> fallback));
	}

	@Test
	void blendResolvesThenUsesColorsLookup() {
		var viaColors = handle("colors");
		var fallback = handle("fallback");
		DustComposition gold = DustComposition.of(ResourceKey.create(Registries.TRIM_MATERIAL, Identifier.fromNamespaceAndPath("test", "gold")));
		PaletteSource blend = new PaletteSource.Blend(gold);

		assertSame(viaColors, ArmorTrimTextures.select(blend, id -> Optional.empty(),
			p -> p.equals(TrimsGaloreTestPalettes.HOT_PINK) ? Optional.of(viaColors) : Optional.empty(),
			c -> c.equals(gold) ? Optional.of(TrimsGaloreTestPalettes.HOT_PINK) : Optional.empty(), () -> fallback));
		// Nothing resolves, or the texture can't be built: fall back.
		assertSame(fallback, ArmorTrimTextures.select(blend, id -> Optional.empty(), p -> Optional.of(viaColors),
			c -> Optional.empty(), () -> fallback));
		assertSame(fallback, ArmorTrimTextures.select(blend, id -> Optional.empty(), p -> Optional.empty(),
			c -> Optional.of(TrimsGaloreTestPalettes.HOT_PINK), () -> fallback));
	}
}
