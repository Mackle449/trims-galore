package io.github.mackle449.trimsgalore.pricing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PigmentTest {
	private static final String GOLD_JSON = "{\"material\":\"minecraft:gold\",\"shades\":["
		+ IntStream.range(0, 8).mapToObj(i -> "[0." + (9 - i) + ",0.0" + i + ",0.1]").reduce((x, y) -> x + "," + y).orElseThrow() + "]}";

	@Test
	void decodesAndRoundTrips() {
		Pigment gold = Pigment.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(GOLD_JSON)).getOrThrow(false, error -> {
		});
		assertEquals(new ResourceLocation("minecraft:gold"), gold.material());
		assertEquals(8, gold.shades().size());
		assertEquals(new Pigment.Lab(0.9, 0.0, 0.1), gold.shades().get(0));
		JsonElement written = Pigment.CODEC.encodeStart(JsonOps.INSTANCE, gold).getOrThrow(false, error -> {
		});
		assertEquals(gold, Pigment.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow(false, error -> {
		}));
	}

	@Test
	void needsExactlyEightShadesOfThreeNumbers() {
		JsonObject seven = JsonParser.parseString(GOLD_JSON).getAsJsonObject();
		seven.get("shades").getAsJsonArray().remove(7);
		assertTrue(Pigment.CODEC.parse(JsonOps.INSTANCE, seven).error().isPresent());
		JsonObject twoNumbers = JsonParser.parseString(GOLD_JSON).getAsJsonObject();
		twoNumbers.get("shades").getAsJsonArray().set(0, JsonParser.parseString("[0.5, 0.1]"));
		assertTrue(Pigment.CODEC.parse(JsonOps.INSTANCE, twoNumbers).error().isPresent());
		assertTrue(Pigment.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"shades\":[]}")).error().isPresent());
	}

	@Test
	void tableIsInIdOrderAndLaterEntryReplaces() {
		Pigment b = new Pigment(new ResourceLocation("b:b"), java.util.Collections.nCopies(8, new Pigment.Lab(0.5, 0, 0)));
		Pigment a = new Pigment(new ResourceLocation("a:a"), java.util.Collections.nCopies(8, new Pigment.Lab(0.5, 0.1, 0)));
		PigmentTable table = PigmentTable.of(List.of(b, a));
		assertEquals(List.of(a.material(), b.material()), List.copyOf(table.pigments().keySet()));
	}

	@Test
	void tuningFileDecodesAndMatchesTheDefaults() throws Exception {
		try (java.io.InputStream in = PigmentTest.class.getResourceAsStream("/data/trimsgalore/trimsgalore/dust_tuning.json")) {
			JsonElement json = JsonParser.parseReader(new java.io.InputStreamReader(in));
			assertEquals(DustTuning.DEFAULT, DustTuning.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(false, error -> {
		}));
		}
		assertEquals(1, DustTuning.DEFAULT.baseCount());
		assertEquals(new ResourceLocation("trimsgalore:stylish_gem"), DustTuning.DEFAULT.baseItem());
		assertEquals(0.01, DustTuning.DEFAULT.mixTolerance());
		// old fields are ignored
		assertEquals(DustTuning.DEFAULT, DustTuning.CODEC.parse(JsonOps.INSTANCE,
			JsonParser.parseString("{\"items_per_shade\":3,\"shards_item\":\"x:y\",\"shards_count\":9}")).getOrThrow(false, error -> {
		}));
		assertTrue(DustTuning.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"mix_tolerance\":0.5}")).error().isPresent());
		assertTrue(DustTuning.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"max_pigments\":4}")).error().isPresent());
	}
}
