package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundCustomPayloadPacket;
import java.util.function.Function;
import java.util.Collection;
import net.minecraft.network.FriendlyByteBuf;
import io.github.mackle449.trimsgalore.platform.Payload;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import io.github.mackle449.trimsgalore.EasierRecipes;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimTooltips;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.TrimMaterials;

/** Wiring each loader does on its own: recipe condition, join and game rule events, clientbound payloads, tooltips. */
public class LoaderGlueGameTests {
	/** How a client's payload arrives. A channel per type (Fabric) is the default; Forge's test setup sets its own. */
	static Function<Payload, ServerboundCustomPayloadPacket> serverbound = payload ->
		new ServerboundCustomPayloadPacket(payload.type().id(), PayloadFuzzGameTests.encoded(payload));

	/** The payloads of one type among what was sent: Fabric has a channel per type, Forge one channel with an id byte first. */
	static <T extends Payload> List<T> sent(Collection<Object> messages, Payload.Type<T> type) {
		List<T> payloads = new ArrayList<>();
		for (Object message : messages) {
			if (message instanceof ClientboundCustomPayloadPacket packet) {
				boolean own = packet.getIdentifier().equals(type.id());
				if (own || packet.getIdentifier().equals(TrimsGalore.id("main"))) {
					FriendlyByteBuf data = packet.getData();
					if (!own) {
						data.readByte();
					}
					try {
						T payload = type.read().apply(data);
						if (!data.isReadable()) {
							payloads.add(payload);
						}
					} catch (RuntimeException otherType) {
						// Forge's one channel: another type's bytes
					}
				}
			}
		}
		return payloads;
	}

	@SharedTest
	public void recipeConditionFollowsTheConfig(GameTestHelper helper) {
		helper.assertTrue(!TrimsGaloreConfig.useObsidian(), "setup: config is not the default (useObsidian on)");
		var recipes = helper.getLevel().getRecipeManager();
		helper.assertTrue(recipes.byKey(TrimsGalore.id("blank_trim_template")).isPresent(), "blank_trim_template missing");
		helper.assertTrue(recipes.byKey(TrimsGalore.id("blank_trim_template_obsidian")).isEmpty(), "blank_trim_template_obsidian loaded");
		helper.succeed();
	}

	@SharedTest
	public void joinSendsTheConfigAndAGameRuleChangeResendsPricing(GameTestHelper helper) {
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		Knows.join(helper, connection);
		helper.assertTrue(sent(channel.outboundMessages(), ConfigSyncPayload.TYPE).contains(new ConfigSyncPayload(TrimsGaloreConfig.useObsidian(),
			TrimsGaloreConfig.requireKnowledge(), TrimsGaloreConfig.allowGlow(), TrimsGaloreConfig.grindstoneStripsTrims(),
			TrimsGaloreConfig.allowDrawnTrims())), "no config sync among " + channel.outboundMessages());
		MinecraftServer server = helper.getLevel().getServer();
		var rule = server.getGameRules().getRule(EasierRecipes.RULE);
		helper.assertTrue(!rule.get(), "easier_recipes is not off by default");
		channel.outboundMessages().clear();
		// Set and restored within this tick, so no other test sees it.
		try {
			rule.set(true, server);
			helper.assertTrue(sent(channel.outboundMessages(), PricingDataPayload.TYPE).stream().anyMatch(PricingDataPayload::easierRecipes),
				"no pricing resent: " + channel.outboundMessages());
		} finally {
			rule.set(false, server);
		}
		helper.succeed();
	}

	@SharedTest
	public void tooltipLinesGoBeforeTheAdvancedItemId(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		List<Component> lines = new ArrayList<>(new ItemStack(Items.STICK).getTooltipLines(null, TooltipFlag.ADVANCED));
		int id = lines.stream().map(Component::getString).toList().indexOf("minecraft:stick");
		helper.assertTrue(id > 0, "setup: no id line in " + lines);
		ItemStack stick = new ItemStack(Items.STICK);
		TrimsGaloreComponents.DUST.set(stick, DustComposition.of(TrimMaterials.GOLD));
		List<Component> ours = new ArrayList<>();
		TrimTooltips.append(stick, registries, ours::add, TooltipFlag.ADVANCED);
		helper.assertTrue(!ours.isEmpty(), "setup: no lines of ours");
		List<Component> expected = new ArrayList<>(lines);
		expected.addAll(id, ours);
		TrimTooltips.insert(stick, registries, lines, TooltipFlag.ADVANCED);
		helper.assertTrue(lines.equals(expected), "lines " + lines);
		helper.succeed();
	}

	/** No client joins a test, so each serverbound payload is put on the connection as one would send it. */
	@SharedTest
	public void everyClientPayloadArrivesThroughTheLoadersChannel(GameTestHelper helper) {
		for (Payload payload : PayloadFuzzGameTests.everyServerbound()) {
			ServerPlayer player = Knows.player(helper);
			ServerboundCustomPayloadPacket packet = serverbound.apply(payload);
			// A byte too many: only our receiver disconnects for that, so it got there.
			FriendlyByteBuf padded = new FriendlyByteBuf(packet.getData().copy().writeByte(0));
			player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(packet.getIdentifier(), padded));
			helper.assertTrue(!player.connection.isAcceptingMessages(), payload.type().id() + " never reached its receiver");
		}
		ServerPlayer player = Knows.player(helper);
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
		TrimsGaloreComponents.DUST.set(dust, DustComposition.of(TrimMaterials.GOLD));
		player.setItemInHand(InteractionHand.OFF_HAND, dust);
		player.connection.handleCustomPayload(serverbound.apply(new SaveHeldDustPayload()));
		helper.assertTrue(Journal.data(player).size() == 1, "the save did not apply");
		player.connection.handleCustomPayload(serverbound.apply(new RenameJournalEntryPayload(0, "Sent")));
		helper.assertTrue(Journal.data(player).entries().get(0).name().equals("Sent"), "the rename did not apply");
		helper.succeed();
	}
}
