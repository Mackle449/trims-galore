package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.mortar.FloorCrop;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The baked-quad side of item icons and the mortar. */
class ItemTrimQuadsTest {
	/** The front face over the unit sprite covers the whole texture, and a sunk copy loses its bottom quarter. */
	@Test
	void unitSpriteQuadsCoverTheTextureAndCropAtTheFloor() {
		BakedQuad front = new FaceBakery().bakeQuad(new Vector3f(0, 0, 7.5f), new Vector3f(16, 16, 8.5f),
			new BlockElementFace(null, -1, "", new BlockFaceUV(new float[] {0, 0, 16, 16}, 0)), ItemTrimQuads.unitSprite(),
			Direction.SOUTH, BlockModelRotation.X0_Y0, null, true, TrimsGalore.id("front"));
		assertRange(front, 1, 0, 1); // y
		assertRange(front, 4, 0, 1); // u
		assertRange(front, 5, 0, 1); // v
		List<BakedQuad> sunk = FloorCrop.crop(List.of(front), 1);
		assertEquals(1, sunk.size());
		assertRange(sunk.get(0), 1, 0.25f, 1);
		assertRange(sunk.get(0), 5, 0, 0.75f);
	}

	/** An overlay frame is mostly clear, so its quads take the trim's shape, not the frame's own. */
	@Test
	void overlayQuadsFollowTheTrimUnderThem() {
		var cache = new CustomTrimTextureCache(new FakeTextureStore(), CustomTrimTextureCache.DEFAULT_MAX_BYTES, () -> 0);
		var trim = new CustomTrimTextureCache.AlphaMask(2, 1, new int[] {255, 0});
		ItemTrimQuads quads = new ItemTrimQuads(cache);
		List<BakedQuad> overlay = quads.getOverlay(TrimsGalore.id("overlay"), trim);
		// Front and back span the texture (clear texels are discarded); the east edge sits where the trim texel ends.
		BakedQuad east = overlay.stream().filter(q -> q.getDirection() == Direction.EAST).findFirst().orElseThrow();
		assertRange(east, 0, 0.5f, 0.5f);
	}

	private static void assertRange(BakedQuad quad, int offset, float min, float max) {
		float low = Float.MAX_VALUE;
		float high = -Float.MAX_VALUE;
		for (int v = 0; v < 4; v++) {
			float value = Float.intBitsToFloat(quad.getVertices()[v * 8 + offset]);
			low = Math.min(low, value);
			high = Math.max(high, value);
		}
		assertEquals(min, low, 1e-5f);
		assertEquals(max, high, 1e-5f);
	}

	/** 1.20.1 has no composite item model: the mortar's is written out, so it must follow both block models. */
	@Test
	void mortarItemModelIsTheBowlAndThePestle() throws IOException {
		JsonArray expected = model("block/mortar_and_pestle").getAsJsonArray("elements").deepCopy();
		expected.addAll(model("block/mortar_pestle").getAsJsonArray("elements"));
		assertEquals(expected, model("item/mortar_and_pestle").getAsJsonArray("elements"));
	}

	private static JsonObject model(String path) throws IOException {
		try (var in = ItemTrimQuadsTest.class.getResourceAsStream("/assets/trimsgalore/models/" + path + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}
}
