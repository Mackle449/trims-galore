package io.github.mackle449.trimsgalore.platform;

import static io.github.mackle449.trimsgalore.platform.SaveCarryOver.FABRIC;
import static io.github.mackle449.trimsgalore.platform.SaveCarryOver.FORGE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** Fixtures use the shapes the loaders save on 1.20.1: both store the bare value, Forge two compounds deep. */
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
		put(player, layout, attachments(journal(), knowledge()));
		return player;
	}

	private static void put(CompoundTag player, SaveCarryOver.SaveLayout layout, Tag attachments) {
		CompoundTag at = player;
		for (int i = 0; i < layout.path().size() - 1; i++) {
			CompoundTag next = at.getCompound(layout.path().get(i));
			at.put(layout.path().get(i), next);
			at = next;
		}
		at.put(layout.path().get(layout.path().size() - 1), attachments);
	}

	private static CompoundTag get(CompoundTag player, SaveCarryOver.SaveLayout layout) {
		CompoundTag at = player;
		for (String key : layout.path()) {
			at = at.getCompound(key);
		}
		return at;
	}

	/** The top key of the layout: gone once nothing of the other loader is left under it. */
	private static String top(SaveCarryOver.SaveLayout layout) {
		return layout.path().get(0);
	}

	@Test
	void fabricSaveLoadsOnForge() {
		CompoundTag tag = player(FABRIC);
		SaveCarryOver.migrate(tag, FORGE);
		CompoundTag expected = player(FORGE);
		assertEquals(expected, tag);
		assertFalse(tag.contains(top(FABRIC)));
	}

	@Test
	void forgeSaveLoadsOnFabric() {
		CompoundTag tag = player(FORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(player(FABRIC), tag);
	}

	@Test
	void bothPresentKeepsOwnAndDropsOther() {
		CompoundTag tag = player(FABRIC);
		CompoundTag own = attachments(new CompoundTag(), new ListTag());
		put(tag, FORGE, own);
		SaveCarryOver.migrate(tag, FORGE);
		assertEquals(attachments(new CompoundTag(), new ListTag()), get(tag, FORGE));
		assertFalse(tag.contains(top(FABRIC)));
	}

	@Test
	void neitherLayoutChangesNothing() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("XpLevel", 4);
		CompoundTag before = tag.copy();
		SaveCarryOver.migrate(tag, FORGE);
		assertEquals(before, tag);
	}

	@Test
	void ownCompoundIsCreatedWhenAbsent() {
		CompoundTag tag = player(FABRIC);
		assertFalse(tag.contains(top(FORGE)));
		SaveCarryOver.migrate(tag, FORGE);
		assertTrue(tag.get(top(FORGE)) instanceof CompoundTag);
	}

	@Test
	void foreignIdsAreNeverTouched() {
		CompoundTag tag = player(FABRIC);
		CompoundTag fabric = get(tag, FABRIC);
		fabric.putInt("othermod:thing", 7);
		CompoundTag own = new CompoundTag();
		own.putInt("othermod:own", 1);
		put(tag, FORGE, own);
		SaveCarryOver.migrate(tag, FORGE);
		assertEquals(7, get(tag, FABRIC).getInt("othermod:thing"));
		assertEquals(1, get(tag, FORGE).getInt("othermod:own"));
		assertFalse(get(tag, FABRIC).contains(JOURNAL));
	}

	@Test
	void emptiedOtherCompoundIsRemoved() {
		CompoundTag tag = player(FORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertFalse(tag.contains(top(FORGE)));
	}

	@Test
	void malformedAttachmentsAreLeftAsIs() {
		CompoundTag tag = player(FORGE);
		put(tag, FABRIC, StringTag.valueOf("junk"));
		CompoundTag before = tag.copy();
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(before, tag);
		SaveCarryOver.migrate(tag, FORGE);
		assertEquals(before, tag);
	}

	@Test
	void restOfForgeDataStays() {
		CompoundTag tag = player(FORGE);
		tag.getCompound("ForgeData").putInt("othermod:data", 3);
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(3, tag.getCompound("ForgeData").getInt("othermod:data"));
		assertFalse(tag.getCompound("ForgeData").contains("PlayerPersisted"));
	}

	@Test
	void roundTripFabricForgeFabricIsTheStart() {
		CompoundTag tag = player(FABRIC);
		SaveCarryOver.migrate(tag, FORGE);
		SaveCarryOver.migrate(tag, FABRIC);
		assertEquals(player(FABRIC), tag);
	}
}
