package io.github.mackle449.trimsgalore.client.config;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.common.MinecraftForge;

/**
 * {@code /trimsgalore_client effects [on|off]}: client-side only (Forge client commands, works on any server); the
 * twin of Fabric's. {@code off} turns all four trim effects off, {@code on}
 * turns them on; no argument lists the four. Applies at once and saves {@code config/trimsgalore-client.json}.
 */
public final class ClientEffectsCommand {
	private ClientEffectsCommand() {
	}

	public static void register() {
		MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> event.getDispatcher().register(
			Commands.literal("trimsgalore_client").then(Commands.literal("effects")
				.executes(ClientEffectsCommand::report)
				.then(Commands.literal("on").executes(c -> set(c, true)))
				.then(Commands.literal("off").executes(c -> set(c, false))))));
	}

	private static int report(CommandContext<CommandSourceStack> context) {
		context.getSource().sendSuccess(ClientEffectsCommand::state, false);
		return 1;
	}

	private static int set(CommandContext<CommandSourceStack> context, boolean on) {
		TrimsGaloreClientConfig.set(TrimsGaloreClientConfig.options().withEffects(on));
		boolean saved = TrimsGaloreClientConfig.save();
		context.getSource().sendSuccess(ClientEffectsCommand::state, false);
		if (!saved) {
			context.getSource().sendFailure(Component.translatable("message.trimsgalore.client.effects.not_saved"));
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
