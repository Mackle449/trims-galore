package io.github.mackle449.trimsgalore.station;

import io.github.mackle449.trimsgalore.TrimsGalore;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registrations of the trimming station: block, item, menu type and the write packet. */
public final class TrimmingStations {
	private static final String NAME = "trimming_station";
	private static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, TrimsGalore.id(NAME));
	private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, TrimsGalore.id(NAME));

	/** A smithing-table copy (wood, axe-mineable by the tag) that drops itself (loot table). */
	public static final Block BLOCK = Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY,
		new TrimmingStationBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE).setId(BLOCK_KEY)));
	public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
		new BlockItem(BLOCK, new Item.Properties().setId(ITEM_KEY).useBlockDescriptionPrefix()));
	/** Extended only because Fabric opens modded menus that way; it carries no data. */
	public static final MenuType<TrimmingStationMenu> MENU = Registry.register(BuiltInRegistries.MENU, TrimsGalore.id(NAME),
		new ExtendedMenuType<TrimmingStationMenu, Unit>((id, inventory, data) -> new TrimmingStationMenu(id, inventory), Unit.STREAM_CODEC));

	private TrimmingStations() {
	}

	/** Forces class initialization (registering block, item, menu), registers the packet and adds the creative entry. */
	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(
			ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks")))
			.register(entries -> entries.accept(ITEM));
		PayloadTypeRegistry.serverboundPlay().register(WriteDesignPayload.TYPE, WriteDesignPayload.STREAM_CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WriteDesignPayload.TYPE,
			(payload, context) -> DesignWriter.handle(context.player(), payload.design(), context.server().getTickCount()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DesignWriter.forget(handler.getPlayer().getUUID()));
	}
}
