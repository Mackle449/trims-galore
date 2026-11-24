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
		Path dir = Path.of(JournalChaptersTest.class.getResource("/data/trimsgalore/recipe").toURI());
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
			JsonArray ingredients = recipe.getAsJsonArray("ingredients");
			assertEquals("minecraft:" + e.getKey() + "_armor_trim_smithing_template", ingredients.get(0).getAsString());
			assertEquals("minecraft:" + e.getValue(), first(ingredients.get(1)), "block of " + e.getKey());
			long shards = 0;
			for (JsonElement ingredient : ingredients) {
				if (!ingredient.isJsonArray() && ingredient.getAsString().equals("trimsgalore:trim_shards")) {
					shards++;
				}
			}
			assertEquals(2, shards, "shard copies take two trim shards (the page shows two): " + e.getKey());
			assertEquals(2, recipe.getAsJsonObject("result").get("count").getAsInt());
		}
	}

	private static String first(JsonElement e) {
		return e.isJsonArray() ? e.getAsJsonArray().get(0).getAsString() : e.getAsString();
	}
}
