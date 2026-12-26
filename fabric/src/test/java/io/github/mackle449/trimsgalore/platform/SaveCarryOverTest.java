package io.github.mackle449.trimsgalore.platform;

import static io.github.mackle449.trimsgalore.platform.SaveCarryOver.FABRIC;
import static io.github.mackle449.trimsgalore.platform.SaveCarryOver.NEOFORGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** Fixtures use the shapes the loaders really save on 1.21.1: both store the bare value, under their own key. */
class SaveCarryOverTest {
	private static final String JOURNAL = "trimsgalore:journal";
	private static final String KNOWLEDGE = "trimsgalore:knowledge";

	private static CompoundTag journal() {
		CompoundTag value = new CompoundTag();
		value.put("designs", new ListTag());
		value.put("entries", new ListTag());
		return value;
	}

	private static ListTag knowledge() {
		ListTag value = new ListTag();
		value.add(StringTag.valueOf("minecraft:coast"));
		return value;
	}

	private static CompoundTag attachments(Tag journal, Tag knowledge) {
		CompoundTag compound = new CompoundTag();
		compound.put(JOURNAL, journal);
		compound.put(KNOWLEDGE, knowledge);
		return compound;
	}

	private static CompoundTag player(SaveCarryOver.SaveLayout layout) {
		CompoundTag player = new CompoundTag();
		player.putInt("XpLevel", 4);
		player.put(layout.key(), attachments(journal(), knowledge()));
		return player;
	}

	@Test
	void fabricSaveLoadsOnNeoForge() {
		CompoundTag tag = player(FABRIC);
		SaveCarryOver.migrate(tag, NEOFORGE);
		CompoundTag expected = player(NEOFORGE);
		assertEquals(expected, tag);
		assertFalse(tag.contains(FABRIC.key()));
	}

	@Test
	void neoForgeSaveLoadsOnFabric() {
		CompoundTag tag = player(NEOFORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(player(FABRIC), tag);
	}

	@Test
	void bothPresentKeepsOwnAndDropsOther() {
		CompoundTag tag = player(FABRIC);
		CompoundTag own = attachments(new CompoundTag(), new ListTag());
		tag.put(NEOFORGE.key(), own);
		SaveCarryOver.migrate(tag, NEOFORGE);
		assertEquals(attachments(new CompoundTag(), new ListTag()), tag.get(NEOFORGE.key()));
		assertFalse(tag.contains(FABRIC.key()));
	}

	@Test
	void neitherLayoutChangesNothing() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("XpLevel", 4);
		CompoundTag before = tag.copy();
		SaveCarryOver.migrate(tag, NEOFORGE);
		assertEquals(before, tag);
	}

	@Test
	void ownCompoundIsCreatedWhenAbsent() {
		CompoundTag tag = player(FABRIC);
		assertFalse(tag.contains(NEOFORGE.key()));
		SaveCarryOver.migrate(tag, NEOFORGE);
		assertTrue(tag.get(NEOFORGE.key()) instanceof CompoundTag);
	}

	@Test
	void foreignIdsAreNeverTouched() {
		CompoundTag tag = player(FABRIC);
		CompoundTag fabric = tag.getCompound(FABRIC.key());
		fabric.putInt("othermod:thing", 7);
		CompoundTag own = new CompoundTag();
		own.putInt("othermod:own", 1);
		tag.put(NEOFORGE.key(), own);
		SaveCarryOver.migrate(tag, NEOFORGE);
		assertEquals(7, tag.getCompound(FABRIC.key()).getInt("othermod:thing"));
		assertEquals(1, tag.getCompound(NEOFORGE.key()).getInt("othermod:own"));
		assertFalse(tag.getCompound(FABRIC.key()).contains(JOURNAL));
	}

	@Test
	void emptiedOtherCompoundIsRemoved() {
		CompoundTag tag = player(NEOFORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertFalse(tag.contains(NEOFORGE.key()));
	}

	@Test
	void malformedAttachmentsAreLeftAsIs() {
		CompoundTag tag = player(NEOFORGE);
		tag.put(FABRIC.key(), StringTag.valueOf("junk"));
		CompoundTag before = tag.copy();
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(before, tag);
		SaveCarryOver.migrate(tag, NEOFORGE);
		assertEquals(before, tag);
	}

	@Test
	void roundTripFabricNeoForgeFabricIsTheStart() {
		CompoundTag tag = player(FABRIC);
		SaveCarryOver.migrate(tag, NEOFORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(player(FABRIC), tag);
	}
}
