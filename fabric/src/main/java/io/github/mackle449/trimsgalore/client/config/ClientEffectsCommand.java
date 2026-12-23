package io.github.mackle449.trimsgalore.client.config;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/**
 * {@code /trimsgalore_client effects [on|off]}: client-side only (Fabric client commands, works on any server). {@code off}
 * turns all four trim effects off, {@code on} turns them on; no argument lists the four. Applies at once and saves {@code config/trimsgalore-client.json}.
 */
public final class ClientEffectsCommand {
	private ClientEffectsCommand() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> dispatcher.register(
			ClientCommandManager.literal("trimsgalore_client").then(ClientCommandManager.literal("effects")
				.executes(ClientEffectsCommand::report)
				.then(ClientCommandManager.literal("on").executes(c -> set(c, true)))
				.then(ClientCommandManager.literal("off").executes(c -> set(c, false))))));
	}

	private static int report(CommandContext<FabricClientCommandSource> context) {
		context.getSource().sendFeedback(state());
		return 1;
	}

	private static int set(CommandContext<FabricClientCommandSource> context, boolean on) {
		TrimsGaloreClientConfig.set(TrimsGaloreClientConfig.options().withEffects(on));
		boolean saved = TrimsGaloreClientConfig.save();
		context.getSource().sendFeedback(state());
		if (!saved) {
			context.getSource().sendError(Component.translatable("message.trimsgalore.client.effects.not_saved"));
		}
		return 1;
	}

	private static Component state() {
		var o = TrimsGaloreClientConfig.options();
		return Component.translatable("message.trimsgalore.client.effects.list", onOff(o.animateStyles()),
			onOff(o.twinklingSparkles()), onOff(o.echoingBlooms()), onOff(o.voidedEffect()));
	}

	private static Component onOff(boolean on) {
		return Component.translatable(on ? "options.on" : "options.off");
	}
}
