package io.github.mackle449.trimsgalore.grindstone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.Reader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * Trimming shards a grindstone gives for one ground trim, from {@code data/trimsgalore/trimsgalore/shards.json}
 * (the highest-priority pack's file wins whole; reloaded with datapacks).
 *
 * @param base   any trim (vanilla or ours)
 * @param style  extra if the trim has a style
 * @param glow   extra if the trim glows
 * @param design extra if the pattern is a custom station design
 */
public record ShardRules(int base, int style, int glow, int design) {
	private static final Codec<Integer> COUNT = Codec.intRange(0, 64);

	public static final Codec<ShardRules> CODEC = RecordCodecBuilder.create(i -> i.group(
		COUNT.optionalFieldOf("base", 1).forGetter(ShardRules::base),
		COUNT.optionalFieldOf("style", 1).forGetter(ShardRules::style),
		COUNT.optionalFieldOf("glow", 1).forGetter(ShardRules::glow),
		COUNT.optionalFieldOf("design", 1).forGetter(ShardRules::design)
	).apply(i, ShardRules::new));

	private static final Identifier FILE = TrimsGalore.id("trimsgalore/shards.json");
	private static volatile ShardRules current = new ShardRules(1, 1, 1, 1);

	/** The rules the connected server last sent (client side; the defaults until then). */
	private static volatile ShardRules synced = new ShardRules(1, 1, 1, 1);

	public static ShardRules current() {
		return current;
	}

	public static ShardRules synced() {
		return synced;
	}

	public static void setSynced(ShardRules rules) {
		synced = rules;
	}

	/** Shards for grinding the trim off {@code stack}; 0 if it has no trim. Our trim's extras count; a vanilla trim is just {@code base}. */
	public int amount(ItemStack stack) {
		TrimsGaloreTrim ours = stack.get(TrimsGaloreComponents.TRIM);
		if (ours == null) {
			return stack.has(DataComponents.TRIM) ? base : 0;
		}
		return base + (ours.style().isPresent() ? style : 0) + (ours.glow() ? glow : 0)
			+ (ours.pattern() instanceof PatternSource.Design ? design : 0);
	}

	/** Registers the datapack reload listener that fills {@link #current()}. */
	public static void register() {
		ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(TrimsGalore.id("shards"), new Loader());
		PayloadTypeRegistry.clientboundPlay().register(ShardRulesPayload.TYPE, ShardRulesPayload.STREAM_CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ServerPlayNetworking.send(handler.getPlayer(), new ShardRulesPayload(current)));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resourceManager, success) -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				ServerPlayNetworking.send(player, new ShardRulesPayload(current));
			}
		});
	}

	private static final class Loader extends SimplePreparableReloadListener<ShardRules> {
		@Override
		protected ShardRules prepare(ResourceManager manager, ProfilerFiller profiler) {
			ShardRules rules = new ShardRules(1, 1, 1, 1);
			Resource top = manager.getResource(FILE).orElse(null);
			if (top != null) {
				try (Reader reader = top.openAsReader()) {
					rules = CODEC.parse(JsonOps.INSTANCE, GsonHelper.parse(reader)).getOrThrow();
				} catch (Exception e) {
					TrimsGalore.LOGGER.error("Bad {} in pack {}: {}", FILE, top.sourcePackId(), e.toString());
				}
			}
			return rules;
		}

		@Override
		protected void apply(ShardRules rules, ResourceManager manager, ProfilerFiller profiler) {
			current = rules;
		}
	}
}
