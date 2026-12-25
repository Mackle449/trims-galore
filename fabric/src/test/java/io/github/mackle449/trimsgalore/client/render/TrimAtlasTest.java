package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class TrimAtlasTest {
	private final VanillaResources resources = new VanillaResources();

	@Test
	void paletteFilesComeFromTheIdElseTheMergedAtlas() {
		assertEquals(new ResourceLocation("textures/trims/color_palettes/gold_darker.png"),
			TrimAtlas.paletteFile(resources, new ResourceLocation("trim/gold_darker")));
		// Coal is a vanilla-namespace material of ours: its palette is only where our atlas permutation says.
		assertEquals(new ResourceLocation("trimsgalore", "textures/trims/color_palettes/coal.png"),
			TrimAtlas.paletteFile(resources, new ResourceLocation("trim/coal")));
		assertEquals(TrimAtlas.BASE_KEY,
			TrimAtlas.paletteKey(resources, new ResourceLocation("trims/models/armor/sentry")));
	}
}
