package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class UncoloredDataTest {
	@Test
	void paletteNoneHasWireIdThreeAndRoundTrips() {
		assertEquals(3, PaletteSource.Type.NONE.id);
		assertEquals("none", PaletteSource.Type.NONE.getSerializedName());
		ByteBuf buf = Unpooled.buffer();
		PaletteSource.STREAM_CODEC.encode(buf, new PaletteSource.None());
		assertEquals(1, buf.readableBytes());
		assertEquals(3, buf.getByte(0));
		assertEquals(new PaletteSource.None(), PaletteSource.STREAM_CODEC.decode(buf));
		// The existing ids never move.
		assertEquals(0, PaletteSource.Type.REF.id);
		assertEquals(1, PaletteSource.Type.COLORS.id);
		assertEquals(2, PaletteSource.Type.BLEND.id);
	}

	@Test
	void paletteNoneJsonRoundTrips() {
		JsonElement json = PaletteSource.CODEC.encodeStart(JsonOps.INSTANCE, new PaletteSource.None()).getOrThrow();
		assertEquals("none", json.getAsJsonObject().get("type").getAsString());
		assertEquals(new PaletteSource.None(), PaletteSource.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"type\":\"none\"}")).getOrThrow());
	}

	@Test
	void onlyEffectsWithTheirOwnColorsSupportUncolored() {
		assertTrue(new StyleEffect.Magmatic().supportsUncolored());
		assertTrue(new StyleEffect.Pulsing(40, 7f).supportsUncolored()); // the rainbow
		assertTrue(new StyleEffect.Slime().supportsUncolored());
		assertFalse(new StyleEffect.Glowing().supportsUncolored());
		assertFalse(new StyleEffect.Twinkling().supportsUncolored());
	}
}
