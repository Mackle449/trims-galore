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
	private static final KnowledgeData KNOWLEDGE = new KnowledgeData(Set.of(ResourceLocation.parse("minecraft:coast"),
		ResourceLocation.parse("minecraft:dune"), ResourceLocation.parse("minecraft:bolt")));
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
		NbtIo.writeCompressed(saved, file);
		try {
			CompoundTag loaded = helper.getLevel().getServer().getPlayerList().load(player).orElseThrow();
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
		CompoundTag attachments = saved.getCompound(own.key());
		// The layout itself: the bare encoded value under each id, on both loaders.
		helper.assertTrue(JournalData.CODEC.encodeStart(NbtOps.INSTANCE, JOURNAL).getOrThrow().equals(attachments.get(SaveCarryOver.IDS.get(0))),
			"journal not saved bare: " + attachments);
		helper.assertTrue(KnowledgeData.CODEC.encodeStart(NbtOps.INSTANCE, KNOWLEDGE).getOrThrow().equals(attachments.get(SaveCarryOver.IDS.get(1))),
			"knowledge not saved bare: " + attachments);
		saved.remove(own.key());
		saved.put(SaveCarryOver.other(own).key(), attachments);
		return saved;
	}

	private static void check(GameTestHelper helper, ServerPlayer player, CompoundTag loaded) {
		helper.assertTrue(loaded.contains(Services.PLAYER_DATA.saveLayout().key()), "own layout missing: " + loaded);
		helper.assertTrue(!loaded.contains(SaveCarryOver.other(Services.PLAYER_DATA.saveLayout()).key()), "other layout still present: " + loaded);
		helper.assertTrue(Knowledge.DATA.get(player).equals(KNOWLEDGE), "knowledge " + Knowledge.DATA.get(player));
		helper.assertTrue(Journal.DATA.get(player).equals(JOURNAL), "journal " + Journal.DATA.get(player));
	}
}
