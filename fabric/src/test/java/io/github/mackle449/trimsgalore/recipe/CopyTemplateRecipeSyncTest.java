package io.github.mackle449.trimsgalore.recipe;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CopyTemplateRecipeSyncTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** NeoForge syncs recipes when JEI asks; a datapack-loaded one that can't be encoded disconnects the player. */
	@Test
	void loadedRecipeCanBeSynced() {
		CopyTemplateRecipe loaded = CopyTemplateRecipe.MAP_CODEC.codec().parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
		assertDoesNotThrow(() -> CopyTemplateRecipe.STREAM_CODEC.encode(null, loaded));
	}
}
