package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which glowing worn trims take the shader-pack pass. Without a pack the vanilla path stays as it was. */
class ShaderGlowTest {
	private static boolean draws(IrisCompat.State iris, boolean glows) {
		return ShaderGlow.draws(iris, glows, false, false);
	}

	@Test
	void neverWithoutIris() {
		assertEquals(false, draws(IrisCompat.State.ABSENT, true));
		assertEquals(false, draws(IrisCompat.State.ABSENT, false));
	}

	@Test
	void neverWithIrisButNoPack() {
		assertEquals(false, draws(IrisCompat.State.NO_PACK, true));
		assertEquals(false, draws(IrisCompat.State.NO_PACK, false));
	}

	@Test
	void onlyGlowingTrimsWithAPack() {
		assertTrue(draws(IrisCompat.State.PACK, true));
		assertEquals(false, draws(IrisCompat.State.PACK, false));
	}

	@Test
	void notInGuiPreviewsOrTheShadowPass() {
		assertEquals(false, ShaderGlow.draws(IrisCompat.State.PACK, true, true, false));
		assertEquals(false, ShaderGlow.draws(IrisCompat.State.PACK, true, false, true));
	}

	@Test
	void strengthIsAFraction() {
		assertTrue(ShaderGlow.STRENGTH > 0f && ShaderGlow.STRENGTH <= 1f);
	}
}
