package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeData;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * What a real 1.21.1 NeoForge server wrote ({@code old-saves/1.21.1/}, ours only) still loads here, through Minecraft's
 * own upgrade and the real player load. 1.21.1 Fabric writes the same values under {@code fabric:attachments}.
 * The 26.3 saves of both loaders are checked in {@link OldSaves}.
 */
public class OldSaveGameTests {
	@GameTest
	public void chestAndMortarItemsSurviveTheUpgrade(GameTestHelper helper) {
		CompoundTag old = fixture("blocks");
		CompoundTag upgraded = DataFixTypes.CHUNK.updateToCurrentVersion(DataFixers.getDataFixer(), old.copy(), version(old));
		HolderLookup.Provider registries = helper.getLevel().registryAccess();
		for (int i = 0; i < old.getListOrEmpty("block_entities").size(); i++) {
			CompoundTag was = old.getListOrEmpty("block_entities").getCompoundOrEmpty(i);
			CompoundTag now = upgraded.getListOrEmpty("block_entities").getCompoundOrEmpty(i);
			String id = was.getStringOr("id", "");
			BlockState state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)).defaultBlockState();
			BlockEntity loaded = BlockEntity.loadStatic(BlockPos.ZERO, state, now, registries);
			var items = was.getListOrEmpty("Items");
			helper.assertTrue(!items.isEmpty(), "fixture " + id + " has no items");
			for (int j = 0; j < items.size(); j++) {
				CompoundTag item = items.getCompoundOrEmpty(j);
				int slot = item.getByteOr("Slot", (byte) -1);
				ItemStack stack = loaded instanceof MortarBlockEntity mortar ? mortar.contents().get(slot) : ((Container) loaded).getItem(slot);
				check(helper, registries, item, stack, id + " slot " + slot);
			}
			if (loaded instanceof MortarBlockEntity mortar) {
				helper.assertTrue(mortar.count() == items.size(), "mortar holds " + mortar.count() + " of " + items.size());
				helper.assertTrue(mortar.progress() == was.getIntOr("progress", -1), "mortar progress " + mortar.progress());
			}
		}
		helper.succeed();
	}

	/** Our components re-encode to exactly the old values; vanilla's names are read from their old JSON text. */
	private static void check(GameTestHelper helper, HolderLookup.Provider registries, CompoundTag old, ItemStack stack, String where) {
		helper.assertTrue(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(old.getStringOr("id", "")), where + ": " + stack);
		helper.assertTrue(stack.getCount() == old.getIntOr("count", 0), where + " count " + stack.getCount());
		CompoundTag components = old.getCompoundOrEmpty("components");
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (String key : components.keySet()) {
			DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(Identifier.parse(key));
			if (type == DataComponents.CUSTOM_NAME || type == DataComponents.ITEM_NAME) {
				var name = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(components.getStringOr(key, "")))
					.getOrThrow();
				helper.assertTrue(name.equals(stack.get(type)), where + " " + key + ": " + stack.get(type));
			} else if (key.startsWith("trimsgalore:")) {
				Tag now = stack.getTyped(type) == null ? null : stack.getTyped(type).encodeValue(ops).getOrThrow();
				helper.assertTrue(now != null && json(components.get(key)).equals(json(now)), where + " " + key + ": " + now);
			}
		}
	}

	@GameTest
	public void journalAndKnowledgeSurviveTheUpgrade(GameTestHelper helper) throws IOException {
		CompoundTag attachments = fixture("attachments");
		MinecraftServer server = helper.getLevel().getServer();
		RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		// NeoForge's bare 1.21.1 layout (the loss), and Fabric's
		for (SaveCarryOver.SaveLayout from : new SaveCarryOver.SaveLayout[] {SaveCarryOver.NEOFORGE, SaveCarryOver.FABRIC}) {
			CompoundTag saved = new CompoundTag();
			saved.put(from.key(), attachments.copy());
			saved.putInt("DataVersion", version(fixture("level")));
			NameAndId id = new NameAndId(UUID.randomUUID(), "old-save-test");
			Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id.id() + ".dat");
			Files.createDirectories(file.getParent());
			NbtIo.writeCompressed(saved, file);
			try {
				CompoundTag loaded = server.getPlayerList().loadPlayerData(id).orElseThrow();
				ServerPlayer player = Knows.player(helper, 0);
				player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), loaded));
				Tag journal = JournalData.CODEC.encodeStart(ops, Journal.DATA.get(player)).getOrThrow();
				helper.assertTrue(json(journal).equals(json(attachments.get(SaveCarryOver.IDS.get(0)))), from.key() + " journal " + journal);
				Tag knowledge = KnowledgeData.CODEC.encodeStart(ops, Knowledge.DATA.get(player)).getOrThrow();
				helper.assertTrue(json(knowledge).equals(json(attachments.get(SaveCarryOver.IDS.get(1)))), from.key() + " knowledge " + knowledge);
			} finally {
				Files.deleteIfExists(file);
			}
		}
		helper.succeed();
	}

	@GameTest
	public void itemsOf263SavesAreUnchanged(GameTestHelper helper) {
		OldSaves.blocks(helper);
	}

	@GameTest
	public void journalAndKnowledgeOf263SavesAreUnchanged(GameTestHelper helper) {
		OldSaves.journalAndKnowledge(helper, () -> Knows.player(helper, 0));
	}

	@GameTest
	public void gameRulesOf263SavesAreUnchanged(GameTestHelper helper) {
		OldSaves.gameRules(helper);
	}

	@GameTest
	public void gameRuleSurvivesTheUpgrade(GameTestHelper helper) {
		CompoundTag old = fixture("level");
		CompoundTag rules = DataFixTypes.LEVEL.updateToCurrentVersion(DataFixers.getDataFixer(), old.copy(), version(old))
			.getCompoundOrEmpty("game_rules");
		helper.assertTrue(rules.getByteOr("trimsgalore:easier_recipes", (byte) -1) == 1, "our rule: " + rules);
		helper.assertTrue(rules.getByteOr("minecraft:keep_inventory", (byte) -1) == 1, "vanilla's rule: " + rules);
		helper.succeed();
	}

	/** Values only: 1.21.1 wrote int lists as int arrays, 26.3 writes plain lists. */
	private static JsonElement json(Tag tag) {
		return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
	}

	private static int version(CompoundTag tag) {
		return tag.getIntOr("DataVersion", -1);
	}

	private static CompoundTag fixture(String name) {
		try (InputStream in = OldSaveGameTests.class.getResourceAsStream("/old-saves/1.21.1/" + name + ".snbt")) {
			return TagParser.parseCompoundFully(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException | CommandSyntaxException e) {
			throw new IllegalStateException("fixture " + name, e);
		}
	}
}
