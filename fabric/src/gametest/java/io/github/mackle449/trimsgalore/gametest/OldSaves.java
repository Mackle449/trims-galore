package io.github.mackle449.trimsgalore.gametest;

import com.google.gson.JsonElement;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.EasierRecipes;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeData;
import io.github.mackle449.trimsgalore.mortar.MortarBlockEntity;
import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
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
import net.minecraft.world.level.gamerules.GameRuleMap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * What unchanged 26.3 builds wrote on both loaders ({@code old-saves/26.3/}) loads here equal to what was saved.
 * Vanilla and common code only: NeoForge's smoke tests compile this file too.
 */
public final class OldSaves {
	private static final List<String> WRITERS = List.of("fabric", "neoforge");

	private OldSaves() {
	}

	/** Chest (vanilla, custom and drawn trims, dusts, a written template) and two mortars. */
	public static void blocks(GameTestHelper helper) {
		HolderLookup.Provider registries = helper.getLevel().registryAccess();
		RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (String writer : WRITERS) {
			CompoundTag old = fixture("blocks-" + writer);
			CompoundTag upgraded = DataFixTypes.CHUNK.updateToCurrentVersion(DataFixers.getDataFixer(), old.copy(), version(old));
			var entities = old.getListOrEmpty("block_entities");
			helper.assertTrue(entities.size() == 3, writer + ": " + entities.size() + " block entities");
			for (int i = 0; i < entities.size(); i++) {
				CompoundTag was = entities.getCompoundOrEmpty(i);
				String id = was.getStringOr("id", "");
				BlockState state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)).defaultBlockState();
				BlockEntity loaded = BlockEntity.loadStatic(BlockPos.ZERO, state,
					upgraded.getListOrEmpty("block_entities").getCompoundOrEmpty(i), registries);
				var items = was.getListOrEmpty("Items");
				helper.assertTrue(!items.isEmpty(), writer + " " + id + " has no items");
				for (int j = 0; j < items.size(); j++) {
					CompoundTag item = items.getCompoundOrEmpty(j).copy();
					int slot = item.getByteOr("Slot", (byte) -1);
					item.remove("Slot");
					ItemStack stack = loaded instanceof MortarBlockEntity mortar ? mortar.contents().get(slot) : ((Container) loaded).getItem(slot);
					Tag now = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
					helper.assertTrue(json(item).equals(json(now)), writer + " " + id + " slot " + slot + ": " + now);
				}
				if (loaded instanceof MortarBlockEntity mortar) {
					helper.assertTrue(mortar.count() == items.size(), writer + " mortar holds " + mortar.count() + " of " + items.size());
					helper.assertTrue(mortar.progress() == was.getIntOr("progress", -1), writer + " mortar progress " + mortar.progress());
				}
			}
		}
		helper.succeed();
	}

	/** Journal entries and designs, and knowledge, through the real player load. */
	public static void journalAndKnowledge(GameTestHelper helper, Supplier<ServerPlayer> players) {
		MinecraftServer server = helper.getLevel().getServer();
		RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		for (SaveCarryOver.SaveLayout writer : new SaveCarryOver.SaveLayout[] {SaveCarryOver.FABRIC, SaveCarryOver.NEOFORGE}) {
			CompoundTag saved = fixture("attachments-" + (writer == SaveCarryOver.FABRIC ? "fabric" : "neoforge"));
			CompoundTag values = saved.getCompoundOrEmpty(writer.key());
			NameAndId id = new NameAndId(UUID.randomUUID(), "old-save-test");
			Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id.id() + ".dat");
			ServerPlayer player = players.get();
			try {
				Files.createDirectories(file.getParent());
				NbtIo.writeCompressed(saved, file);
				try {
					CompoundTag loaded = server.getPlayerList().loadPlayerData(id).orElseThrow();
					player.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), loaded));
				} finally {
					Files.deleteIfExists(file);
				}
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			Tag journal = JournalData.CODEC.encodeStart(ops, Journal.DATA.get(player)).getOrThrow();
			Tag journalWas = unwrap(writer, values.get(SaveCarryOver.IDS.get(0)));
			helper.assertTrue(json(journalWas).equals(json(journal)), writer.key() + " journal " + journal);
			Tag knowledge = KnowledgeData.CODEC.encodeStart(ops, Knowledge.DATA.get(player)).getOrThrow();
			// A set: the order it is written in carries no meaning.
			Set<JsonElement> knowledgeWas = elements(unwrap(writer, values.get(SaveCarryOver.IDS.get(1))));
			helper.assertTrue(!knowledgeWas.isEmpty() && knowledgeWas.equals(elements(knowledge)), writer.key() + " knowledge " + knowledge);
		}
		helper.succeed();
	}

	/** {@code easier_recipes} (and every other rule written), read by vanilla's saved-data storage from the old file. */
	public static void gameRules(GameTestHelper helper) {
		for (String writer : WRITERS) {
			CompoundTag old = fixture("game_rules-" + writer);
			GameRuleMap rules;
			try {
				Path folder = Files.createTempDirectory("trimsgalore-rules");
				Path file = Files.createDirectories(folder.resolve("minecraft")).resolve("game_rules.dat");
				NbtIo.writeCompressed(old, file);
				try (SavedDataStorage storage = new SavedDataStorage(folder, DataFixers.getDataFixer(), helper.getLevel().registryAccess())) {
					rules = storage.get(GameRuleMap.TYPE);
				}
				Files.delete(file);
				Files.delete(file.getParent());
				Files.delete(folder);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
			helper.assertTrue(rules != null, writer + ": no game rules loaded");
			helper.assertTrue(Boolean.TRUE.equals(rules.get(EasierRecipes.RULE.get())), writer + ": easier_recipes " + rules.get(EasierRecipes.RULE.get()));
			CompoundTag now = (CompoundTag) GameRuleMap.CODEC.encodeStart(NbtOps.INSTANCE, rules).getOrThrow();
			CompoundTag was = old.getCompoundOrEmpty("data");
			for (String key : was.keySet()) {
				Tag value = now.get(key);
				helper.assertTrue(value != null && json(was.get(key)).equals(json(value)), writer + " " + key + ": " + value);
			}
		}
		helper.succeed();
	}

	/** NeoForge saves an attachment as {@code {v: value}}, Fabric the bare value. */
	private static Tag unwrap(SaveCarryOver.SaveLayout writer, Tag saved) {
		return writer == SaveCarryOver.NEOFORGE ? ((CompoundTag) saved).get("v") : saved;
	}

	private static Set<JsonElement> elements(Tag list) {
		Set<JsonElement> set = new HashSet<>();
		json(list).getAsJsonArray().forEach(set::add);
		return set;
	}

	private static JsonElement json(Tag tag) {
		return NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, tag);
	}

	private static int version(CompoundTag tag) {
		return tag.getIntOr("DataVersion", -1);
	}

	private static CompoundTag fixture(String name) {
		try (InputStream in = OldSaves.class.getResourceAsStream("/old-saves/26.3/" + name + ".snbt")) {
			return TagParser.parseCompoundFully(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (IOException | CommandSyntaxException e) {
			throw new IllegalStateException("fixture " + name, e);
		}
	}
}
