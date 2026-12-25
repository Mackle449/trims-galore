package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.EasierRecipes;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.TrimsGaloreSounds;
import io.github.mackle449.trimsgalore.advancement.TrimsGaloreTriggers;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.Registered;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.station.WriteDesignPayload;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrimPredicate;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerPayloads;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** NeoForge's own glue; everything else is in the shared suite. */
public class NeoForgeGameTests {
	@GameTestGenerator
	public static Collection<TestFunction> neoForge() {
		return TestFunctions.of(NeoForgeGameTests.class);
	}

	private static boolean exists(Registry<?> registry, ResourceLocation id) {
		return registry != null && registry.containsKey(id);
	}

	/** Everything our code registers exists after NeoForge's registry events, and the easier-recipes rule defaults off. */
	@SharedTest
	public void registriesPopulated(GameTestHelper helper) {
		Set<ResourceLocation> registries = new HashSet<>();
		for (Class<?> owner : List.of(TrimsGaloreItems.class, Mortars.class, TrimmingStations.class, DustTuners.class,
				TrimsGaloreComponents.class, TrimsGaloreSounds.class, TrimsGaloreTriggers.class, TrimsGaloreTrimPredicate.class, EasierRecipes.class)) {
			for (Field field : owner.getDeclaredFields()) {
				if (!Modifier.isStatic(field.getModifiers()) || !Registered.class.isAssignableFrom(field.getType())) {
					continue;
				}
				Registered<?> entry;
				try {
					field.setAccessible(true);
					entry = (Registered<?>) field.get(null);
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
				ResourceLocation registry = entry.key().registry();
				helper.assertTrue(exists(BuiltInRegistries.REGISTRY.get(registry), entry.id()), entry.id() + " missing from " + registry);
				helper.assertTrue(entry.get() != null, entry.id() + " has no value");
				registries.add(registry);
			}
		}
		for (var key : List.of(Registries.ITEM, Registries.BLOCK, Registries.BLOCK_ENTITY_TYPE, Registries.MENU, Registries.DATA_COMPONENT_TYPE)) {
			helper.assertTrue(registries.contains(key.location()), "no Registered field in " + key.location());
		}
		for (String id : List.of("smithing_dust_trim", "smithing_design_trim", "copy_template")) {
			helper.assertTrue(exists(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id(id)), "recipe serializer " + id);
		}
		helper.assertTrue(exists(BuiltInRegistries.LOOT_FUNCTION_TYPE, TrimsGalore.id("random_trim")), "loot function random_trim");
		for (String id : List.of("knowledge", "journal")) {
			helper.assertTrue(exists(NeoForgeRegistries.ATTACHMENT_TYPES, TrimsGalore.id(id)), "attachment " + id);
		}
		for (var type : List.of(ConfigSyncPayload.TYPE, ShardRulesPayload.TYPE, KnowledgeLevelsPayload.TYPE, PricingDataPayload.TYPE)) {
			helper.assertTrue(NetworkRegistry.getCodec(type.id(), ConnectionProtocol.PLAY, PacketFlow.CLIENTBOUND) != null, "clientbound " + type.id());
		}
		for (var type : List.<CustomPacketPayload.Type<?>>of(SaveHeldDustPayload.TYPE, RenameJournalEntryPayload.TYPE, DeleteJournalEntryPayload.TYPE,
				RenameJournalDesignPayload.TYPE, DeleteJournalDesignPayload.TYPE, WriteDesignPayload.TYPE, TunerPayloads.Craft.TYPE,
				TunerPayloads.Modify.TYPE, TunerPayloads.Layout.TYPE)) {
			helper.assertTrue(NetworkRegistry.getCodec(type.id(), ConnectionProtocol.PLAY, PacketFlow.SERVERBOUND) != null, "serverbound " + type.id());
		}
		helper.assertTrue(!helper.getLevel().getGameRules().getBoolean(EasierRecipes.RULE),
			"easier_recipes is not off by default");
		helper.succeed();
	}

	/** Our join tables must be out before the login event (the shared suite checks the config sync itself). */
	@SharedTest
	public void tablesAreSentBeforeTheLoginEvent(GameTestHelper helper) {
		// Recipe viewers start on the recipe packet, so our tables must be out before the login event that follows it.
		List<Object> beforeLogin = new ArrayList<>();
		Consumer<PlayerEvent.PlayerLoggedInEvent> snapshot = event -> beforeLogin.addAll(
			((EmbeddedChannel) ((ServerPlayer) event.getEntity()).connection.getConnection().channel()).outboundMessages());
		NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, snapshot);
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		Knows.join(helper, connection);
		NeoForge.EVENT_BUS.unregister(snapshot);
		for (Class<?> type : List.of(PricingDataPayload.class, ShardRulesPayload.class)) {
			helper.assertTrue(beforeLogin.stream().anyMatch(message -> message instanceof ClientboundCustomPayloadPacket(CustomPacketPayload payload)
				&& type.isInstance(payload)), type.getSimpleName() + " not sent before the login event");
		}
		helper.succeed();
	}
}
