package io.github.mackle449.trimsgalore;

import io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers;
import io.github.mackle449.trimsgalore.command.TrimsGaloreCommands;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.loot.TrimmedLoot;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.PlayerDataPayload;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.pricing.PigmentTable;
import io.github.mackle449.trimsgalore.recipe.TrimsGaloreRecipes;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.TrimStyles;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TrimsGalore {
	public static final String MOD_ID = "trimsgalore";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}

	/** Loader-independent initialization; each loader's entrypoint calls it. */
	public static void init() {
		TrimsGaloreConfig.load();
		Services.NETWORK.registerClientbound(ConfigSyncPayload.TYPE);
		Services.NETWORK.registerClientbound(PlayerDataPayload.TYPE);
		Services.SERVER_EVENTS.onPlayerJoin(player ->
			Services.NETWORK.send(player, new ConfigSyncPayload(TrimsGaloreConfig.useObsidian(), TrimsGaloreConfig.requireKnowledge(),
				TrimsGaloreConfig.allowGlow(), TrimsGaloreConfig.grindstoneStripsTrims(), TrimsGaloreConfig.allowDrawnTrims())));
		Services.SERVER_EVENTS.onServerStarted(io.github.mackle449.trimsgalore.recipe.DustTrimRecipe::serverStarted);
		Services.SERVER_EVENTS.onServerStopped(io.github.mackle449.trimsgalore.recipe.DustTrimRecipe::serverStopped);
		// Armor trimmed by dust before minecraft:trim was written gains it when worn.
		Services.SERVER_EVENTS.onEquipmentChange((slot, stack) -> {
			if (slot.getType() != net.minecraft.world.entity.EquipmentSlot.Type.HAND) {
				io.github.mackle449.trimsgalore.recipe.DustTrimRecipe.syncVanillaTrim(stack);
			}
		});
		TrimsGaloreSounds.register();
		TrimStyles.register();
		Mortars.register();
		TrimsGaloreItems.register();
		TrimmingStations.register();
		DustTuners.register();
		TrimsGaloreRecipes.register();
		TrimsGaloreTriggers.register();
		Knowledge.register();
		Journal.register();
		ShardRules.register();
		TrimmedLoot.register();
		PigmentTable.register();
		DustTuning.register();
		TrimsGaloreCommands.register();
		LOGGER.info("Trims Galore initialized");
	}
}
