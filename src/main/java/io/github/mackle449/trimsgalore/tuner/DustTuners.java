package io.github.mackle449.trimsgalore.tuner;

import io.github.mackle449.trimsgalore.EasierRecipes;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registrations of the Dust Tuner: block, item, menu type, its packets and the pricing data sync. */
public final class DustTuners {
	private static final String NAME = "dust_tuner";
	private static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, TrimsGalore.id(NAME));
	private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, TrimsGalore.id(NAME));

	/** A smithing-table copy (wood, axe-mineable by the tag) that drops itself (loot table). */
	public static final Block BLOCK = Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY,
		new DustTunerBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE).setId(BLOCK_KEY)));
	public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
		new BlockItem(BLOCK, new Item.Properties().setId(ITEM_KEY).useBlockDescriptionPrefix()));
	/** Extended only because Fabric opens modded menus that way; it carries no data. */
	public static final net.minecraft.world.inventory.MenuType<DustTunerMenu> MENU = Registry.register(BuiltInRegistries.MENU, TrimsGalore.id(NAME),
		new ExtendedMenuType<DustTunerMenu, Unit>((id, inventory, data) -> new DustTunerMenu(id, inventory), Unit.STREAM_CODEC));

	private DustTuners() {
	}

	/** Forces class initialization, registers the packets and the sync, and adds the creative entry. */
	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks")))
			.register(entries -> entries.accept(ITEM));
		PayloadTypeRegistry.serverboundPlay().register(TunerPayloads.Craft.TYPE, TunerPayloads.Craft.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TunerPayloads.Modify.TYPE, TunerPayloads.Modify.STREAM_CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TunerPayloads.Layout.TYPE, TunerPayloads.Layout.STREAM_CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PricingDataPayload.TYPE, PricingDataPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TunerPayloads.Craft.TYPE, (p, c) ->
			DustTuner.handle(c.player(), p.containerId(), menu -> DustTuner.craft(c.player(), menu, p.shades(), p.settings(), p.count())));
		ServerPlayNetworking.registerGlobalReceiver(TunerPayloads.Modify.TYPE, (p, c) ->
			DustTuner.handle(c.player(), p.containerId(), menu -> DustTuner.modify(c.player(), menu, p.shades(), p.settings())));
		ServerPlayNetworking.registerGlobalReceiver(TunerPayloads.Layout.TYPE, (p, c) -> {
			if (c.player().containerMenu instanceof DustTunerMenu menu && menu.containerId == p.containerId()) {
				menu.requestLayout(p.items(), c.player().registryAccess()); // checked and rate-guarded there
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendPricing(handler.getPlayer()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DustTuner.forget(handler.getPlayer().getUUID()));
		GameRuleEvents.changeCallback(EasierRecipes.RULE).register((value, server) ->
			server.getPlayerList().getPlayers().forEach(DustTuners::sendPricing));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				sendPricing(player);
			}
		});
	}

	/** Sends the server's pigments and tuning so the screen prices exactly like the server. */
	private static void sendPricing(ServerPlayer player) {
		ServerPlayNetworking.send(player, PricingDataPayload.current(player.level().getGameRules().get(EasierRecipes.RULE)));
	}
}
