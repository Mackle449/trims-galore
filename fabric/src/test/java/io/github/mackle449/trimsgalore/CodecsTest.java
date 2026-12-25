package io.github.mackle449.trimsgalore;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CodecsTest {
	private static DataResult<Integer> parse(Codec<Integer> codec, String json) {
		return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
	}

	@Test
	void aBadOptionalFieldFailsTheDecode() {
		Codec<Optional<Integer>> codec = Codecs.strictOptionalField("n", Codec.INT).codec();
		assertEquals(Optional.of(Optional.empty()), codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).result());
		assertTrue(codec.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"n\":\"x\"}")).result().isEmpty());
		Codec<Integer> withDefault = Codecs.strictOptionalField("n", Codec.INT, 3).codec();
		assertEquals(Optional.of(3), parse(withDefault, "{}").result());
		assertTrue(parse(withDefault, "{\"n\":[]}").result().isEmpty());
		assertEquals("{}", withDefault.encodeStart(JsonOps.INSTANCE, 3).result().orElseThrow().toString());
	}
}
