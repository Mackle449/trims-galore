package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.EasierRecipes;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.TrimsGaloreSounds;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.platform.Registered;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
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
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

/** Forge's own glue; everything else is in the shared suite. */
public class ForgeGameTests {
	@GameTestGenerator
	public static Collection<TestFunction> forge() {
		return TestFunctions.of(ForgeGameTests.class);
	}

	private static boolean exists(Registry<?> registry, ResourceLocation id) {
		return registry != null && registry.containsKey(id);
	}

	/** Everything our code registers exists after Forge's registry events, and the easier-recipes rule defaults off. */
	@SharedTest
	public void registriesPopulated(GameTestHelper helper) {
		Set<ResourceLocation> registries = new HashSet<>();
		for (Class<?> owner : List.of(TrimsGaloreItems.class, Mortars.class, TrimmingStations.class, DustTuners.class,
				TrimsGaloreSounds.class)) {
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
		for (var key : List.of(Registries.ITEM, Registries.BLOCK, Registries.BLOCK_ENTITY_TYPE, Registries.MENU, Registries.SOUND_EVENT)) {
			helper.assertTrue(registries.contains(key.location()), "no Registered field in " + key.location());
		}
		for (String id : List.of("smithing_dust_trim", "smithing_dust_trim_any", "smithing_design_trim", "copy_template")) {
			helper.assertTrue(exists(BuiltInRegistries.RECIPE_SERIALIZER, TrimsGalore.id(id)), "recipe serializer " + id);
		}
		helper.assertTrue(exists(BuiltInRegistries.LOOT_FUNCTION_TYPE, TrimsGalore.id("random_trim")), "loot function random_trim");
		helper.assertTrue(ForgeRegistries.GLOBAL_LOOT_MODIFIER_SERIALIZERS.get().containsKey(TrimsGalore.id("datapack_tables")),
			"loot modifier datapack_tables");
		helper.assertTrue(!helper.getLevel().getGameRules().getBoolean(EasierRecipes.RULE),
			"easier_recipes is not off by default");
		helper.succeed();
	}

	/** A table pooled as it loaded must be known to the data packs' loot modifier, or it rolls our pools twice. */
	@SharedTest
	public void builtInTablesAreNotPooledTwice(GameTestHelper helper) {
		try {
			Field pooled = Class.forName("io.github.mackle449.trimsgalore.platform.forge.DataPackLoot").getDeclaredField("POOLED");
			pooled.setAccessible(true);
			helper.assertTrue(((Set<?>) pooled.get(null)).contains(helper.getLevel().getServer().getLootData()
				.getLootTable(new ResourceLocation("chests/simple_dungeon"))), "simple_dungeon would get our pools twice");
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		helper.succeed();
	}

	/** Our join tables must be out before the login event (the shared suite checks the config sync itself). */
	@SharedTest
	public void tablesAreSentBeforeTheLoginEvent(GameTestHelper helper) {
		// Recipe viewers start on the recipe packet, so our tables must be out before the login event that follows it.
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		List<Object> beforeLogin = new ArrayList<>();
		Consumer<PlayerEvent.PlayerLoggedInEvent> snapshot = event -> beforeLogin.addAll(channel.outboundMessages());
		MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, PlayerEvent.PlayerLoggedInEvent.class, snapshot);
		Knows.join(helper, connection);
		MinecraftForge.EVENT_BUS.unregister(snapshot);
		helper.assertTrue(!LoaderGlueGameTests.sent(beforeLogin, PricingDataPayload.TYPE).isEmpty(), "pricing not sent before the login event");
		helper.assertTrue(!LoaderGlueGameTests.sent(beforeLogin, ShardRulesPayload.TYPE).isEmpty(), "shard rules not sent before the login event");
		helper.succeed();
	}
}
