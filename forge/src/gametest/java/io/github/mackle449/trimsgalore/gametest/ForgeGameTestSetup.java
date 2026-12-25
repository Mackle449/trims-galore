package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.platform.forge.ForgeNetworkHooks;
import java.lang.reflect.Field;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegisterEvent;

/** Registers the shared suite, Forge's own tests and the test items. */
@Mod(ForgeGameTestSetup.MOD_ID)
@Mod.EventBusSubscriber(modid = ForgeGameTestSetup.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForgeGameTestSetup {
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
		LoaderGlueGameTests.serverbound = ForgeGameTestSetup::packet;
		event.register(SharedGameTests.class);
		event.register(ForgeGameTests.class);
	}

	/** What a client's channel would send: ours, asked for the packet (no client here to send it). */
	private static ServerboundCustomPayloadPacket packet(Payload payload) {
		try {
			Field channel = ForgeNetworkHooks.class.getDeclaredField("CHANNEL");
			channel.setAccessible(true);
			return (ServerboundCustomPayloadPacket) ((SimpleChannel) channel.get(null)).toVanillaPacket(payload, NetworkDirection.PLAY_TO_SERVER);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
