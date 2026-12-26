package io.github.mackle449.trimsgalore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PreviewStandTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** The 3D previews' stand sits at 0,0,0: with the world's light there it draws black underground. */
	@Test
	void previewStandIsFullyLit() {
		ArmorStandRenderState state = new ArmorStandRenderState();
		state.lightCoords = 0;
		assertEquals(LightTexture.FULL_BRIGHT, PreviewStand.forGui(state).lightCoords);
	}
}
