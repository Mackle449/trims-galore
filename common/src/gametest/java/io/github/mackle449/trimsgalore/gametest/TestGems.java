package io.github.mackle449.trimsgalore.gametest;

import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** The gametest mod's own modded trim-material items ({@code test_gem}: no pigment JSON; {@code test_json_gem}: has one). */
public final class TestGems {
	static final String NS = "trimsgalore-gametest";
	static final ResourceLocation GEM = ResourceLocation.fromNamespaceAndPath(NS, "test_gem");
	static final ResourceLocation JSON_GEM = ResourceLocation.fromNamespaceAndPath(NS, "test_json_gem");

	private TestGems() {
	}

	public static void register(BiConsumer<ResourceLocation, Item> registry) {
		registry.accept(GEM, new Item(new Item.Properties()));
		registry.accept(JSON_GEM, new Item(new Item.Properties()));
	}
}
