package io.github.mackle449.trimsgalore.gametest;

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
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.TrimMaterials;

/** Wiring each loader does on its own: recipe condition, join and game rule events, clientbound payloads, tooltips. */
public class LoaderGlueGameTests {
	private static List<CustomPacketPayload> sent(EmbeddedChannel channel) {
		List<CustomPacketPayload> payloads = new ArrayList<>();
		for (Object message : channel.outboundMessages()) {
			if (message instanceof ClientboundCustomPayloadPacket(CustomPacketPayload payload)) {
				payloads.add(payload);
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
		helper.assertTrue(sent(channel).contains(new ConfigSyncPayload(TrimsGaloreConfig.useObsidian(), TrimsGaloreConfig.requireKnowledge(),
			TrimsGaloreConfig.allowGlow(), TrimsGaloreConfig.grindstoneStripsTrims(), TrimsGaloreConfig.allowDrawnTrims())), "no config sync among " + sent(channel));
		MinecraftServer server = helper.getLevel().getServer();
		var rule = server.getGameRules().getRule(EasierRecipes.RULE);
		helper.assertTrue(!rule.get(), "easier_recipes is not off by default");
		channel.outboundMessages().clear();
		// Set and restored within this tick, so no other test sees it.
		try {
			rule.set(true, server);
			helper.assertTrue(sent(channel).stream().anyMatch(p -> p instanceof PricingDataPayload data && data.easierRecipes()),
				"no pricing resent: " + sent(channel));
		} finally {
			rule.set(false, server);
		}
		helper.succeed();
	}

	@SharedTest
	public void tooltipLinesGoBeforeTheAdvancedItemId(GameTestHelper helper) {
		var context = Item.TooltipContext.of(helper.getLevel());
		List<Component> lines = new ArrayList<>(new ItemStack(Items.STICK).getTooltipLines(context, null, TooltipFlag.ADVANCED));
		int id = lines.stream().map(Component::getString).toList().indexOf("minecraft:stick");
		helper.assertTrue(id > 0, "setup: no id line in " + lines);
		ItemStack stick = new ItemStack(Items.STICK);
		stick.set(TrimsGaloreComponents.DUST.get(), DustComposition.of(TrimMaterials.GOLD));
		List<Component> ours = new ArrayList<>();
		TrimTooltips.append(stick, context, ours::add, TooltipFlag.ADVANCED);
		helper.assertTrue(!ours.isEmpty(), "setup: no lines of ours");
		List<Component> expected = new ArrayList<>(lines);
		expected.addAll(id, ours);
		TrimTooltips.insert(stick, context, lines, TooltipFlag.ADVANCED);
		helper.assertTrue(lines.equals(expected), "lines " + lines);
		helper.succeed();
	}
}
