package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.Advancement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The playtest datapacks (playtest/datapacks, not in the mod jar). External packs are not loaded into the GameTest
 * server; instead each function file is parsed by the game's own function parser ({@code CommandFunction.fromLines})
 * and run on the server, and the advancement JSON is parsed with the game's advancement codec.
 */
public class PlaytestPacksGameTests {
	private static Path packs() {
		Path dir = Path.of("").toAbsolutePath();
		while (dir != null && !Files.isDirectory(dir.resolve("playtest/datapacks"))) {
			dir = dir.getParent();
		}
		if (dir == null) {
			throw new IllegalStateException("playtest/datapacks not found above " + Path.of("").toAbsolutePath());
		}
		return dir.resolve("playtest/datapacks");
	}

	private static List<String> lines(String pack, String name) {
		try {
			return Files.readAllLines(packs().resolve(pack + "/data/playtest/function/" + name + ".mcfunction"));
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void run(GameTestHelper helper, String pack, String name, CommandSourceStack source) {
		MinecraftServer server = helper.getLevel().getServer();
		var function = CommandFunction.fromLines(Identifier.fromNamespaceAndPath("playtest", name), server.getFunctions().getDispatcher(), source, lines(pack, name));
		server.getFunctions().execute(function, source);
	}

	private static CommandSourceStack source(GameTestHelper helper, BlockPos pos) {
		return helper.getLevel().getServer().createCommandSourceStack().withLevel(helper.getLevel()).withPosition(Vec3.atBottomCenterOf(pos));
	}

	private static int filled(GameTestHelper helper, BlockPos pos) {
		helper.assertTrue(helper.getLevel().getBlockEntity(pos) instanceof Container, "no chest at " + pos);
		Container chest = (Container) helper.getLevel().getBlockEntity(pos);
		int n = 0;
		for (int i = 0; i < chest.getContainerSize(); i++) {
			n += chest.getItem(i).isEmpty() ? 0 : 1;
		}
		return n;
	}

	@GameTest
	public void workshopBuildsItsStationsAndFillsItsChests(GameTestHelper helper) {
		// High above the test so the 17x7x13 workshop never touches a neighbouring test structure.
		BlockPos origin = helper.absolutePos(new BlockPos(0, 40, 0));
		for (int pass = 0; pass < 2; pass++) { // twice: re-running rebuilds in place
			run(helper, "trims_galore_workshop", "workshop", source(helper, origin));
			var level = helper.getLevel();
			String[] stations = {"trimsgalore:mortar_and_pestle", "trimsgalore:dust_tuner", "trimsgalore:trimming_station",
				"minecraft:smithing_table", "minecraft:grindstone", "minecraft:crafting_table"};
			int[] xs = {-5, -3, -1, 1, 3, 5};
			for (int i = 0; i < stations.length; i++) {
				var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(origin.offset(xs[i], 0, 9)).getBlock());
				helper.assertTrue(id.toString().equals(stations[i]), "station " + stations[i] + " missing, found " + id + " (pass " + pass + ")");
			}
			helper.assertTrue(level.getBlockState(origin.offset(0, 0, 0)).isAir(), "doorway blocked");
			helper.assertTrue(level.getBlockState(origin.offset(-7, 0, 5)).is(Blocks.STONE_BRICKS), "wall missing");
			int templates = filled(helper, origin.offset(-6, 0, 2));
			helper.assertTrue(templates == 18, "templates chest has " + templates + " stacks, expected 18");
			helper.assertTrue(filled(helper, origin.offset(-6, 0, 4)) == 13, "materials chest should hold 11 materials + coal + charcoal");
			helper.assertTrue(filled(helper, origin.offset(-6, 0, 6)) == 15, "additives chest wrong size");
			helper.assertTrue(filled(helper, origin.offset(-6, 0, 8)) == 24, "armor chest should hold 6 sets of 4");
			helper.assertTrue(filled(helper, origin.offset(6, 0, 2)) == 17, "dust chest should hold 17 stacks");
			// A ready dust really decodes: the first dust is a colored (composition) dust; the last is a special one.
			Container dusts = (Container) level.getBlockEntity(origin.offset(6, 0, 2));
			helper.assertTrue(dusts.getItem(0).is(TrimsGaloreItems.TRIMMING_DUST)
				&& dusts.getItem(0).has(io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents.DUST), "colored dust lost its composition");
			helper.assertTrue(io.github.mackle449.trimsgalore.trim.TunedDust.isSpecial(dusts.getItem(16)), "last dust should be special dust");
			helper.assertTrue(dusts.getItem(10).has(io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents.STYLE), "styled dust lost its style");
		}
		helper.succeed();
	}

	@GameTest
	public void unlockSetsKnowledge(GameTestHelper helper) {
		ServerPlayer player = Knows.player(helper, 0);
		run(helper, "trims_galore_workshop", "unlock", source(helper, helper.absolutePos(BlockPos.ZERO)).withEntity(player));
		helper.assertTrue(Knowledge.level(player) == 18, "knowledge " + Knowledge.level(player));
		helper.succeed();
	}

	@GameTest
	public void journalPackGivesOneHiddenJournalAdvancement(GameTestHelper helper) throws IOException {
		MinecraftServer server = helper.getLevel().getServer();
		var json = JsonParser.parseString(Files.readString(packs().resolve("trims_galore_journal/data/playtest/advancement/first_join.json")));
		Advancement advancement = Advancement.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()), json).getOrThrow();
		helper.assertTrue(advancement.display().isEmpty(), "advancement must be hidden (no display, so no toast)");
		helper.assertTrue(advancement.criteria().size() == 1 && advancement.criteria().containsKey("join"), "one tick criterion");
		helper.assertTrue(advancement.rewards().function().isPresent()
			&& advancement.rewards().function().get().getId().toString().equals("playtest:give_journal"), "rewards the give_journal function");
		ServerPlayer player = Knows.player(helper, 0);
		run(helper, "trims_galore_journal", "give_journal", source(helper, helper.absolutePos(BlockPos.ZERO)).withEntity(player));
		int journals = 0;
		for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
			journals += stack.is(TrimsGaloreItems.TRIMMING_JOURNAL) ? stack.getCount() : 0;
		}
		helper.assertTrue(journals == 1, "expected one journal, found " + journals);
		helper.succeed();
	}
}
