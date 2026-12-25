package io.github.mackle449.trimsgalore.gametest;

import com.mojang.authlib.GameProfile;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeData;
import io.github.mackle449.trimsgalore.platform.SaveCarryOver;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.level.storage.LevelResource;

/**
 * A player saved by the other loader keeps the journal and knowledge. Both tests start from a tag this loader really
 * saved and rename its attachments to the other loader's key, so each loader's run proves one direction.
 */
public class SaveCarryOverGameTests {
	private static final KnowledgeData KNOWLEDGE = new KnowledgeData(Set.of(new ResourceLocation("minecraft:coast"),
		new ResourceLocation("minecraft:dune"), new ResourceLocation("minecraft:wild")));
	private static final JournalData JOURNAL = new JournalData(List.of(new JournalEntry("A",
		new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.empty(), false, List.of(), Optional.empty())), List.of());

	/** The singleplayer host's path: {@code PlayerList.load} hands the {@code level.dat} tag straight to {@code load}. */
	@SharedTest
	public void otherLoadersTagLoadsFromMemory(GameTestHelper helper) {
		CompoundTag saved = otherLoadersSave(helper);
		ServerPlayer player = Knows.player(helper, 0);
		player.load(saved);
		check(helper, player, saved);
		helper.succeed();
	}

	/** The dedicated server's path: the player file. */
	@SharedTest
	public void otherLoadersPlayerFileLoads(GameTestHelper helper) throws IOException {
		ServerPlayer player = Knows.player(helper, 0);
		CompoundTag saved = otherLoadersSave(helper);
		Path file = helper.getLevel().getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
		Files.createDirectories(file.getParent());
		NbtIo.writeCompressed(saved, file.toFile());
		try {
			CompoundTag loaded = helper.getLevel().getServer().getPlayerList().load(player);
			check(helper, player, loaded);
		} finally {
			Files.deleteIfExists(file);
		}
		helper.succeed();
	}

	/** A real save of this loader with its attachments moved to the other loader's key. */
	private static CompoundTag otherLoadersSave(GameTestHelper helper) {
		SaveCarryOver.SaveLayout own = Services.PLAYER_DATA.saveLayout();
		ServerPlayer source = Knows.player(helper, 0);
		Knowledge.DATA.set(source, KNOWLEDGE);
		Journal.DATA.set(source, JOURNAL);
		CompoundTag saved = source.saveWithoutId(new CompoundTag());
		CompoundTag attachments = compound(saved, own);
		// The layout itself: the bare encoded value under each id, on both loaders.
		helper.assertTrue(JournalData.CODEC.encodeStart(NbtOps.INSTANCE, JOURNAL).getOrThrow(false, e -> {
		}).equals(attachments.get(SaveCarryOver.IDS.get(0))),
			"journal not saved bare: " + attachments);
		helper.assertTrue(KnowledgeData.CODEC.encodeStart(NbtOps.INSTANCE, KNOWLEDGE).getOrThrow(false, e -> {
		}).equals(attachments.get(SaveCarryOver.IDS.get(1))),
			"knowledge not saved bare: " + attachments);
		// Move them by hand (not with the code under test): take them out of this loader's place, put them in the other's.
		saved.remove(own.path().get(0));
		CompoundTag at = saved;
		for (String key : SaveCarryOver.other(own).path()) {
			CompoundTag next = new CompoundTag();
			at.put(key, next);
			at = next;
		}
		for (String id : SaveCarryOver.IDS) {
			at.put(id, attachments.get(id).copy());
		}
		return saved;
	}

	/** The compound at the end of the layout's path; empty if it is not there. */
	private static CompoundTag compound(CompoundTag player, SaveCarryOver.SaveLayout layout) {
		CompoundTag at = player;
		for (String key : layout.path()) {
			at = at.getCompound(key);
		}
		return at;
	}

	private static void check(GameTestHelper helper, ServerPlayer player, CompoundTag loaded) {
		SaveCarryOver.SaveLayout own = Services.PLAYER_DATA.saveLayout();
		SaveCarryOver.SaveLayout other = SaveCarryOver.other(own);
		for (String id : SaveCarryOver.IDS) {
			helper.assertTrue(compound(loaded, own).contains(id), id + " not in this loader's place: " + loaded);
			helper.assertTrue(!compound(loaded, other).contains(id), id + " still in the other's place: " + loaded);
		}
		helper.assertTrue(Knowledge.DATA.get(player).equals(KNOWLEDGE), "knowledge " + Knowledge.DATA.get(player));
		helper.assertTrue(Journal.DATA.get(player).equals(JOURNAL), "journal " + Journal.DATA.get(player));
		// And back: what this loader saves next is what the other one's code would move to its own place.
		CompoundTag back = player.saveWithoutId(new CompoundTag());
		SaveCarryOver.migrate(back, other);
		for (String id : SaveCarryOver.IDS) {
			helper.assertTrue(compound(back, other).get(id).equals(compound(loaded, own).get(id)), id + " did not move back: " + back);
		}
	}
}
