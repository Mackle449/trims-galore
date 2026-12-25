package io.github.mackle449.trimsgalore.client.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class JournalChaptersTest {
	/** The shard copy recipe page pairs each template with its block: pinned against the recipe JSONs. */
	@Test
	void shardCopyPageMirrorsTheRecipeFiles() throws IOException, URISyntaxException {
		Path dir = Path.of(JournalChaptersTest.class.getResource("/data/trimsgalore/recipes").toURI());
		List<String> files;
		try (Stream<Path> all = Files.list(dir)) {
			files = all.map(p -> p.getFileName().toString()).filter(n -> n.endsWith("_template_shard_copy.json")).sorted().toList();
		}
		assertEquals(files.size(), JournalChapters.SHARD_COPY_BLOCKS.size(), "one page entry per shard copy recipe");
		for (Map.Entry<String, String> e : JournalChapters.SHARD_COPY_BLOCKS.entrySet()) {
			Path file = dir.resolve(e.getKey() + "_template_shard_copy.json");
			assertTrue(Files.exists(file), "no recipe file for " + e.getKey());
			JsonObject recipe;
			try (Reader in = Files.newBufferedReader(file)) {
				recipe = JsonParser.parseReader(in).getAsJsonObject();
			}
			assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString(), e.getKey());
			JsonArray pattern = recipe.getAsJsonArray("pattern");
			assertEquals(List.of(" T ", " B ", "S S"), pattern.asList().stream().map(JsonElement::getAsString).toList(),
				"the page draws this layout: " + e.getKey());
			JsonObject key = recipe.getAsJsonObject("key");
			assertEquals("minecraft:" + e.getKey() + "_armor_trim_smithing_template", item(key.get("T")));
			assertEquals("minecraft:" + e.getValue(), item(key.get("B")), "block of " + e.getKey());
			assertEquals("trimsgalore:trim_shards", item(key.get("S")), e.getKey());
			assertEquals(2, recipe.getAsJsonObject("result").get("count").getAsInt());
		}
	}

	/** The item of a 1.20.1 ingredient ({@code {"item": ...}}), the first one of a list. */
	private static String item(JsonElement e) {
		return (e.isJsonArray() ? e.getAsJsonArray().get(0) : e).getAsJsonObject().get("item").getAsString();
	}
}
