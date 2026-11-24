package io.github.mackle449.trimsgalore.advancement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The Trims Galore advancement tab as data: every file parses, parents exist, one root, every title/description has a lang key. */
class AdvancementDataTest {
	private static final Path RESOURCES = Path.of("src/main/resources");

	private static JsonObject read(Path file) throws IOException {
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	@Test
	void everyAdvancementHasItsParentAndLangKeys() throws IOException {
		List<Path> files;
		try (Stream<Path> stream = Files.list(RESOURCES.resolve("data/trimsgalore/advancement"))) {
			files = stream.filter(f -> f.toString().endsWith(".json")).toList();
		}
		assertTrue(files.size() >= 30, "the whole tab is there: " + files.size());
		JsonObject lang = read(RESOURCES.resolve("assets/trimsgalore/lang/en_us.json"));
		Set<String> ids = new HashSet<>();
		files.forEach(f -> ids.add(f.getFileName().toString().replace(".json", "")));
		int roots = 0;
		for (Path file : files) {
			String id = file.getFileName().toString().replace(".json", "");
			JsonObject adv = read(file);
			if (adv.has("parent")) {
				String parent = adv.get("parent").getAsString();
				assertTrue(parent.startsWith("trimsgalore:") && ids.contains(parent.substring("trimsgalore:".length())), id + ": missing parent " + parent);
			} else {
				roots++;
				assertEquals("minecraft:block/deepslate", adv.getAsJsonObject("display").get("background").getAsString());
			}
			JsonObject display = adv.getAsJsonObject("display");
			for (String field : new String[] {"title", "description"}) {
				String key = display.getAsJsonObject(field).get("translate").getAsString();
				assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), id + ": no lang key " + key);
			}
			assertTrue(adv.getAsJsonObject("criteria").size() > 0, id + ": no criteria");
		}
		assertEquals(1, roots, "one root");
	}
}
