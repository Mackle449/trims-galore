package io.github.mackle449.trimsgalore.knowledge;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * Player knowledge: how many distinct trim patterns they have recorded (0-18 for vanilla). A player data attachment
 * (persistent, kept on death, synced to the owning client). Templates record themselves: a throttled server-tick scan
 * of each player's inventory (and cursor) records any template's pattern; nothing is consumed.
 */
public final class Knowledge {
	public static final AttachmentType<KnowledgeData> ATTACHMENT = AttachmentRegistry.create(TrimsGalore.id("knowledge"), builder -> builder
		.persistent(KnowledgeData.CODEC)
		.copyOnDeath()
		.syncWith(KnowledgeData.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** Ticks between inventory scans per player (spread across players by entity id). */
	private static final int SCAN_INTERVAL = 10;

	private Knowledge() {
	}

	/** Forces the attachment's registration and starts the template scan. */
	public static void register() {
		TemplatePatterns.register();
		KnowledgeLevels.register();
		PayloadTypeRegistry.clientboundPlay().register(KnowledgeLevelsPayload.TYPE, KnowledgeLevelsPayload.STREAM_CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendLevels(handler.getPlayer()));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				sendLevels(player);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> KnowledgeGate.forget(handler.getPlayer()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + player.getId()) % SCAN_INTERVAL == 0) {
					scan(player);
				}
			}
		});
	}

	private static void sendLevels(ServerPlayer player) {
		ServerPlayNetworking.send(player, new KnowledgeLevelsPayload(KnowledgeLevels.current()));
	}

	public static KnowledgeData data(Player player) {
		return player.getAttachedOrElse(ATTACHMENT, KnowledgeData.EMPTY);
	}

	/** The player's knowledge level (works on the client too, via the synced attachment). */
	public static int level(Player player) {
		return data(player).level();
	}

	/**
	 * The level gates use: full knowledge for players with infinite materials (creative) and when the config turns
	 * {@code requireKnowledge} off, else {@link #level}.
	 */
	public static int effectiveLevel(Player player) {
		return player.hasInfiniteMaterials() || !required(player) ? Integer.MAX_VALUE : level(player);
	}

	/** The config's {@code requireKnowledge} as it applies to {@code player}: a client player reads the server's synced value. */
	public static boolean required(Player player) {
		return player.level().isClientSide() ? TrimsGaloreConfig.syncedRequireKnowledge() : TrimsGaloreConfig.requireKnowledge();
	}

	public static boolean has(Player player, int needed) {
		return needed <= 0 || effectiveLevel(player) >= needed;
	}

	/** Records {@code pattern}; false if already known. Shows "Recorded: ..." in the action bar for a new one. */
	public static boolean record(ServerPlayer player, Identifier pattern) {
		KnowledgeData data = data(player);
		if (data.has(pattern)) {
			return false;
		}
		player.setAttached(ATTACHMENT, data.with(pattern));
		TrimsGaloreTriggers.KNOWLEDGE_COUNT.get().trigger(player, level(player));
		Map<Item, Identifier> templates = TemplatePatterns.of(player.level().getServer());
		Component name = player.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN)
			.get(ResourceKey.create(Registries.TRIM_PATTERN, pattern))
			.<Component>map(h -> h.value().description())
			.orElse(Component.literal(pattern.toString()));
		player.sendOverlayMessage(Component.translatable("trimsgalore.knowledge.recorded", name, level(player),
			Math.max(level(player), TemplatePatterns.total(templates))));
		return true;
	}

	public static void set(ServerPlayer player, KnowledgeData data) {
		player.setAttached(ATTACHMENT, data);
		TrimsGaloreTriggers.KNOWLEDGE_COUNT.get().trigger(player, data.level());
	}

	/** Knowledge n = the first n known patterns by id (capped at what exists); returns the level set. For testing. */
	public static int setLevel(ServerPlayer player, int n) {
		List<Identifier> ids = new ArrayList<>(new LinkedHashSet<>(TemplatePatterns.of(player.level().getServer()).values()));
		ids.sort(Comparator.comparing(Identifier::toString));
		Set<Identifier> chosen = new LinkedHashSet<>(ids.subList(0, Math.min(Math.max(n, 0), ids.size())));
		set(player, new KnowledgeData(chosen));
		return chosen.size();
	}

	/** Records the pattern of every template in the player's inventory and cursor; returns how many were new. */
	public static int scan(ServerPlayer player) {
		Map<Item, Identifier> templates = TemplatePatterns.of(player.level().getServer());
		int recorded = 0;
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			recorded += scanStack(player, templates, inventory.getItem(i));
		}
		recorded += scanStack(player, templates, player.containerMenu.getCarried());
		TrimsGaloreTriggers.KNOWLEDGE_COUNT.get().trigger(player, level(player)); // catches players who already knew patterns before the advancements existed
		return recorded;
	}

	private static int scanStack(ServerPlayer player, Map<Item, Identifier> templates, ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		Identifier pattern = templates.get(stack.getItem());
		return pattern != null && record(player, pattern) ? 1 : 0;
	}
}
