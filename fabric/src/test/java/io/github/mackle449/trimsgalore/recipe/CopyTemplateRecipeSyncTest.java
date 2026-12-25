package io.github.mackle449.trimsgalore.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CopyTemplateRecipeSyncTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Recipes are synced to clients; a datapack-loaded one that can't be encoded disconnects the player. */
	@Test
	void loadedRecipeCanBeSynced() {
		ResourceLocation id = new ResourceLocation("trimsgalore", "copy_template");
		CopyTemplateRecipe loaded = CopyTemplateRecipe.SERIALIZER.fromJson(id, new JsonObject());
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		CopyTemplateRecipe.SERIALIZER.toNetwork(buf, loaded);
		assertEquals(id, CopyTemplateRecipe.SERIALIZER.fromNetwork(id, buf).getId());
		assertEquals(0, buf.readableBytes());
	}
}
