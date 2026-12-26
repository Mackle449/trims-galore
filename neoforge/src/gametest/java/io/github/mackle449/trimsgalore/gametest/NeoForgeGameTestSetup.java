package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Registers the shared suite, NeoForge's own tests and the test items. */
@Mod(NeoForgeGameTestSetup.MOD_ID)
@EventBusSubscriber(modid = NeoForgeGameTestSetup.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class NeoForgeGameTestSetup {
	static final String MOD_ID = "trimsgalore_gametest";

	@SubscribeEvent
	public static void registerItems(RegisterEvent event) {
		event.register(Registries.ITEM, registry -> {
			GametestItems.register(registry::register);
			TestGems.register(registry::register);
		});
	}

	@SubscribeEvent
	public static void registerTests(RegisterGameTestsEvent event) {
		Knows.connectionSetup = NetworkRegistry::configureMockConnection;
		event.register(SharedGameTests.class);
		event.register(NeoForgeGameTests.class);
	}
}
