package io.github.mackle449.trimsgalore;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.mortar.MortarTuning;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import java.io.InputStreamReader;
import org.junit.jupiter.api.Test;

/** The built-in "Easier Recipes" pack's tuning files. */
class EasierRecipesPackTest {
	private static <T> T read(String name, Codec<T> codec) throws Exception {
		try (var in = EasierRecipesPackTest.class.getResourceAsStream(
				"/resourcepacks/easier_recipes/data/trimsgalore/trimsgalore/" + name + ".json")) {
			return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(in))).getOrThrow();
		}
	}

	@Test
	void packFilesDecodeToTheCheaperCosts() throws Exception {
		assertEquals(64, read("dust_tuning", DustTuning.CODEC).dustsPerMaterialItem());
		assertEquals(8, read("mortar_tuning", MortarTuning.CODEC).dustsPerGem());
	}
}
