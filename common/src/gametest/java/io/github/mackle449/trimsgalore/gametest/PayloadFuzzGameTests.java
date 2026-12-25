package io.github.mackle449.trimsgalore.gametest;

import net.minecraft.core.Holder;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import java.util.Base64;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.StyleParamSpec;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.platform.Payload;
import io.github.mackle449.trimsgalore.journal.SaveSharedDustPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalData;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.station.DesignWriter;
import io.github.mackle449.trimsgalore.station.DesignWriter.Result;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
import io.github.mackle449.trimsgalore.station.WriteDesignPayload;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.tuner.DustTuner;
import io.github.mackle449.trimsgalore.tuner.DustTunerMenu;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import io.github.mackle449.trimsgalore.tuner.TunerPayloads;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.zip.Deflater;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.TrimMaterials;

/**
 * Hostile client payloads (release hardening): every one of the ten client-to-server payloads is fed bad indices, names,
 * container ids, counts and bytes through the same server-side entry its network receiver calls, and through its
 * {@code Payload.Type} reader. Each case asserts nothing escapes, nothing changes (journal, menu slots, inventory), and a bad buffer
 * throws a clean {@link RuntimeException} quickly instead of allocating or hanging.
 */
public class PayloadFuzzGameTests {
	private static final int[] BAD_INDEXES = {-1, -2, Integer.MIN_VALUE, JournalData.MAX_ENTRIES, 1000, Integer.MAX_VALUE};
	private static final String[] BAD_NAMES = {"", " ", "   \t ", "\u00a7", "\u00a7\u00a7\u00a7\u00a7", "\u0000\n\r\t\u007f", "\u0000", "\u00a7 \u0000 \u00a7"};
	private static final String[] ODD_NAMES = {"\u00a74Red", "Tab\there", "a\u0000b", "x".repeat(33), "x".repeat(64), "\u00a7".repeat(40) + "ok",
		"\ud83d\ude00".repeat(40), "  padded  "};

	private int cases;

	private void done(GameTestHelper helper, String payload) {
		io.github.mackle449.trimsgalore.TrimsGalore.LOGGER.info("payload-fuzz: {} = {} cases", payload, cases);
		helper.succeed();
	}

	/** One case: {@code body} must not throw. */
	private void run(GameTestHelper helper, String what, Runnable body) {
		cases++;
		try {
			body.run();
		} catch (Throwable t) {
			helper.fail(what + " escaped: " + t);
		}
	}

	// ---- state snapshots ----

	private static List<ItemStack> items(ServerPlayer player) {
		List<ItemStack> all = new ArrayList<>();
		for (Slot slot : player.containerMenu.slots) {
			all.add(slot.getItem().copy());
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			all.add(player.getInventory().getItem(i).copy());
		}
		all.add(player.getItemInHand(InteractionHand.OFF_HAND).copy());
		return all;
	}

	private static Map<Item, Integer> totals(ServerPlayer player) {
		Map<Item, Integer> totals = new java.util.HashMap<>();
		for (ItemStack stack : items(player)) {
			if (!stack.isEmpty()) {
				totals.merge(stack.getItem(), stack.getCount(), Integer::sum);
			}
		}
		return totals;
	}

	private static void sameItems(GameTestHelper helper, List<ItemStack> before, ServerPlayer player, String what) {
		List<ItemStack> after = items(player);
		helper.assertTrue(before.size() == after.size(), what + ": slot count changed");
		for (int i = 0; i < before.size(); i++) {
			helper.assertTrue(ItemStack.matches(before.get(i), after.get(i)), what + ": item " + i + " changed " + before.get(i) + " -> " + after.get(i));
		}
	}

	// ---- codec fuzzing ----

	private static FriendlyByteBuf buf() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	/** The reader must throw a RuntimeException (never an Error, never slowly) on the bytes {@code writer} writes. */
	private void rejects(GameTestHelper helper, Payload.Type<?> type, String what, Consumer<FriendlyByteBuf> writer) {
		FriendlyByteBuf in = buf();
		writer.accept(in);
		cases++;
		long start = System.nanoTime();
		try {
			type.read().apply(in);
			helper.fail(what + ": decoded instead of throwing");
		} catch (RuntimeException expected) {
			// clean rejection
		} catch (Throwable t) {
			helper.fail(what + ": threw " + t);
		}
		helper.assertTrue(System.nanoTime() - start < 2_000_000_000L, what + ": took too long");
	}

	/** Random bytes: a RuntimeException or a decoded value are both fine; an Error or a hang is not. */
	private void garbage(GameTestHelper helper, Payload.Type<?> type, String what, int rounds) {
		Random random = new Random(what.hashCode());
		for (int round = 0; round < rounds; round++) {
			byte[] bytes = new byte[random.nextInt(300)];
			random.nextBytes(bytes);
			// Half start as a compound tag holding "v", so the NBT readers get past the first byte.
			FriendlyByteBuf in = buf();
			if (round % 2 == 0) {
				in.writeBytes(new byte[] {Tag.TAG_COMPOUND, 0, 0, Tag.TAG_COMPOUND, 0, 1, 'v'});
			}
			in.writeBytes(bytes);
			cases++;
			long start = System.nanoTime();
			try {
				type.read().apply(in);
			} catch (RuntimeException expected) {
				// clean rejection
			} catch (Throwable t) {
				helper.fail(what + " round " + round + ": threw " + t);
			}
			helper.assertTrue(System.nanoTime() - start < 2_000_000_000L, what + " round " + round + ": took too long");
		}
	}

	/** A string as a hostile client writes it: no length cap on the writing side. */
	private static void rawString(FriendlyByteBuf b, String text) {
		byte[] bytes = text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
		b.writeVarInt(bytes.length);
		b.writeBytes(bytes);
	}

	/** An NBT payload as {@code Payload.writeCodec} frames it: the value under "v" of a compound. */
	private static void wrapped(FriendlyByteBuf b, Tag value) {
		CompoundTag tag = new CompoundTag();
		tag.put("v", value);
		b.writeNbt(tag);
	}

	// ---- journal ----

	/** A player whose journal holds two dusts and a design, and the data to compare against. */
	private static JournalData journalPlayer(GameTestHelper helper, ServerPlayer player) {
		for (var material : List.of(TrimMaterials.GOLD, TrimMaterials.IRON)) {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
			TrimsGaloreComponents.DUST.set(dust, DustComposition.of(material));
			player.setItemInHand(InteractionHand.OFF_HAND, dust);
			helper.assertTrue(Journal.saveHeld(player) == Journal.Result.SAVED, "setup: dust not saved");
		}
		ItemStack template = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get());
		TrimsGaloreComponents.DESIGN.set(template, new TrimDesign(Optional.of("Fuzz"), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty()));
		player.setItemInHand(InteractionHand.OFF_HAND, template);
		helper.assertTrue(Journal.saveHeld(player) == Journal.Result.SAVED, "setup: design not saved");
		return Journal.data(player);
	}

	@SharedTest
	public void saveHeldDustRejectsNonSaveableOffhands(GameTestHelper helper) {
		cases = 0;
		ServerPlayer player = Knows.player(helper);
		JournalData before = journalPlayer(helper, player);
		ItemStack plainDust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get()); // a dust that carries no look
		ItemStack bareTemplate = new ItemStack(TrimsGaloreItems.WRITTEN_TRIM_TEMPLATE.get()); // written, no design
		ItemStack blank = new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 64);
		for (ItemStack held : List.of(ItemStack.EMPTY, new ItemStack(Items.STONE, 64), new ItemStack(Items.DIAMOND_HELMET), plainDust, bareTemplate, blank)) {
			player.setItemInHand(InteractionHand.OFF_HAND, held.copy());
			List<ItemStack> items = items(player);
			run(helper, "saveHeld " + held, () -> Journal.saveHeld(player));
			helper.assertTrue(Journal.data(player).equals(before), "journal changed for " + held);
			sameItems(helper, items, player, "saveHeld " + held);
		}
		// A known dust is a duplicate: no change, and nothing consumed.
		ItemStack gold = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get(), 5);
		TrimsGaloreComponents.DUST.set(gold, DustComposition.of(TrimMaterials.GOLD));
		player.setItemInHand(InteractionHand.OFF_HAND, gold);
		run(helper, "saveHeld duplicate", () -> helper.assertTrue(Journal.saveHeld(player) == Journal.Result.DUPLICATE, "not a duplicate"));
		helper.assertTrue(Journal.data(player).equals(before) && player.getItemInHand(InteractionHand.OFF_HAND).getCount() == 5, "duplicate changed state");
		// The packet has no fields: any buffer decodes to the same unit.
		garbage(helper, SaveHeldDustPayload.TYPE, "SaveHeldDust codec", 5);
		done(helper, "SaveHeldDust");
	}

	@SharedTest
	public void saveHeldDustRefusesAFullJournal(GameTestHelper helper) {
		cases = 0;
		ServerPlayer player = Knows.player(helper);
		JournalData data = JournalData.EMPTY;
		for (int i = 1; i <= JournalData.MAX_ENTRIES; i++) {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
			Map<net.minecraft.resources.ResourceKey<net.minecraft.world.item.armortrim.TrimMaterial>, Integer> weights = new java.util.HashMap<>();
			weights.put(TrimMaterials.GOLD, i);
			weights.put(TrimMaterials.IRON, DustComposition.TOTAL - i);
			TrimsGaloreComponents.DUST.set(dust, DustComposition.create(weights).getOrThrow(false, e -> {
			}));
			player.setItemInHand(InteractionHand.OFF_HAND, dust);
			Journal.saveHeld(player);
		}
		data = Journal.data(player);
		helper.assertTrue(data.entries().size() == JournalData.MAX_ENTRIES, "setup: journal not full");
		ItemStack extra = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get(), 3);
		TrimsGaloreComponents.DUST.set(extra, DustComposition.of(TrimMaterials.COPPER));
		player.setItemInHand(InteractionHand.OFF_HAND, extra);
		JournalData full = data;
		run(helper, "saveHeld full", () -> helper.assertTrue(Journal.saveHeld(player) == Journal.Result.FULL, "not refused"));
		helper.assertTrue(Journal.data(player).equals(full) && player.getItemInHand(InteractionHand.OFF_HAND).getCount() == 3, "full journal changed state");
		done(helper, "SaveHeldDust (full)");
	}

	@SharedTest
	public void renameAndDeleteEntryRejectHostileInput(GameTestHelper helper) {
		cases = 0;
		ServerPlayer player = Knows.player(helper);
		JournalData before = journalPlayer(helper, player);
		for (int index : BAD_INDEXES) {
			run(helper, "rename index " + index, () -> helper.assertTrue(!Journal.rename(player, index, "Fine"), "rename accepted index " + index));
			run(helper, "delete index " + index, () -> helper.assertTrue(!Journal.delete(player, index), "delete accepted index " + index));
			helper.assertTrue(Journal.data(player).equals(before), "journal changed for index " + index);
		}
		for (String name : BAD_NAMES) {
			run(helper, "rename name " + name.length(), () -> helper.assertTrue(!Journal.rename(player, 0, name), "rename accepted junk name"));
			helper.assertTrue(Journal.data(player).equals(before), "journal changed for a junk name");
		}
		run(helper, "rename null name", () -> helper.assertTrue(!Journal.rename(player, 0, null), "rename accepted null"));
		for (String name : ODD_NAMES) {
			run(helper, "rename odd name " + name.length(), () -> Journal.rename(player, 0, name));
			String stored = Journal.data(player).entries().get(0).name();
			helper.assertTrue(stored.length() <= TrimDesign.MAX_NAME_LENGTH && !stored.contains("\u00a7")
				&& stored.codePoints().noneMatch(Character::isISOControl), "stored name not clean: " + stored);
			helper.assertTrue(Journal.data(player).entries().size() == before.entries().size() && Journal.data(player).designs().equals(before.designs()),
				"odd name changed more than a name");
		}
		codecCases(helper, RenameJournalEntryPayload.TYPE, "RenameJournalEntry");
		garbage(helper, DeleteJournalEntryPayload.TYPE, "DeleteJournalEntry codec", 40);
		rejects(helper, DeleteJournalEntryPayload.TYPE, "DeleteJournalEntry truncated varint", b -> b.writeByte(0x80));
		rejects(helper, DeleteJournalEntryPayload.TYPE, "DeleteJournalEntry overlong varint", b -> b.writeBytes(new byte[] {-1, -1, -1, -1, -1, -1, 1}));
		rejects(helper, DeleteJournalEntryPayload.TYPE, "DeleteJournalEntry empty", b -> { });
		done(helper, "RenameJournalEntry + DeleteJournalEntry");
	}

	@SharedTest
	public void renameAndDeleteDesignRejectHostileInput(GameTestHelper helper) {
		cases = 0;
		ServerPlayer player = Knows.player(helper);
		JournalData before = journalPlayer(helper, player);
		for (int index : new int[] {-1, Integer.MIN_VALUE, JournalData.MAX_DESIGNS, 1, 1000, Integer.MAX_VALUE}) { // 1 = one past the single design
			run(helper, "renameDesign index " + index, () -> helper.assertTrue(!Journal.renameDesign(player, index, "Fine"), "accepted index " + index));
			run(helper, "deleteDesign index " + index, () -> helper.assertTrue(!Journal.deleteDesign(player, index), "accepted index " + index));
			helper.assertTrue(Journal.data(player).equals(before), "journal changed for design index " + index);
		}
		for (String name : BAD_NAMES) {
			run(helper, "renameDesign name " + name.length(), () -> helper.assertTrue(!Journal.renameDesign(player, 0, name), "accepted junk name"));
			helper.assertTrue(Journal.data(player).equals(before), "journal changed for a junk design name");
		}
		for (String name : ODD_NAMES) {
			run(helper, "renameDesign odd name " + name.length(), () -> Journal.renameDesign(player, 0, name));
			String stored = Journal.data(player).designs().get(0).name().orElse("");
			helper.assertTrue(stored.length() <= TrimDesign.MAX_NAME_LENGTH && !stored.contains("\u00a7")
				&& stored.codePoints().noneMatch(Character::isISOControl), "stored design name not clean: " + stored);
			helper.assertTrue(Journal.data(player).entries().equals(before.entries()), "odd name changed the dusts");
		}
		codecCases(helper, RenameJournalDesignPayload.TYPE, "RenameJournalDesign");
		garbage(helper, DeleteJournalDesignPayload.TYPE, "DeleteJournalDesign codec", 40);
		rejects(helper, DeleteJournalDesignPayload.TYPE, "DeleteJournalDesign empty", b -> { });
		done(helper, "RenameJournalDesign + DeleteJournalDesign");
	}

	/** The (int index, String name) readers: oversized and malformed names and truncated buffers. */
	private void codecCases(GameTestHelper helper, Payload.Type<?> type, String what) {
		rejects(helper, type, what + " name 65 chars", b -> { b.writeVarInt(0); b.writeUtf("x".repeat(65)); });
		rejects(helper, type, what + " name 100000 chars", b -> { b.writeVarInt(0); rawString(b, "x".repeat(100_000)); });
		rejects(helper, type, what + " declared length 2^30", b -> { b.writeVarInt(0); b.writeVarInt(1 << 30); b.writeBytes(new byte[8]); });
		rejects(helper, type, what + " negative length", b -> { b.writeVarInt(0); b.writeVarInt(-5); });
		rejects(helper, type, what + " length past the buffer", b -> { b.writeVarInt(0); b.writeVarInt(40); b.writeBytes(new byte[3]); });
		rejects(helper, type, what + " no name", b -> b.writeVarInt(3));
		rejects(helper, type, what + " empty", b -> { });
		garbage(helper, type, what + " codec", 60);
	}

	// ---- journal paste: a whole entry as NBT ----

	private static CompoundTag entryTag() {
		return (CompoundTag) JournalEntry.CODEC.encodeStart(NbtOps.INSTANCE, new JournalEntry("A",
			new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD)), Optional.empty(), false, List.of(), Optional.empty()))
			.getOrThrow(false, e -> {
			});
	}

	private static ListTag mix(int materials) {
		ListTag list = new ListTag();
		for (int i = 0; i < materials; i++) {
			CompoundTag entry = new CompoundTag();
			entry.putString("material", "minecraft:m" + i);
			entry.putInt("weight", 1);
			list.add(entry);
		}
		return list;
	}

	private void rejectsEntry(GameTestHelper helper, String what, Consumer<CompoundTag> spoil) {
		CompoundTag entry = entryTag();
		spoil.accept(entry);
		rejects(helper, SaveSharedDustPayload.TYPE, "journal_paste " + what, b -> wrapped(b, entry));
	}

	@SharedTest
	public void journalPasteCodecRejectsHostileEntries(GameTestHelper helper) {
		cases = 0;
		FriendlyByteBuf good = buf();
		wrapped(good, entryTag());
		helper.assertTrue(SaveSharedDustPayload.TYPE.read().apply(good).entry().name().equals("A"), "setup: the good entry does not read");
		rejects(helper, SaveSharedDustPayload.TYPE, "empty", b -> { });
		rejects(helper, SaveSharedDustPayload.TYPE, "no tag", b -> b.writeByte(0));
		rejects(helper, SaveSharedDustPayload.TYPE, "no v", b -> b.writeNbt(new CompoundTag()));
		rejects(helper, SaveSharedDustPayload.TYPE, "v is a number", b -> wrapped(b, net.minecraft.nbt.IntTag.valueOf(3)));
		rejectsEntry(helper, "33 char name", e -> e.putString("name", "x".repeat(33)));
		rejectsEntry(helper, "control characters", e -> e.putString("name", "a\u0000b"));
		rejectsEntry(helper, "no palette", e -> e.remove("palette"));
		rejectsEntry(helper, "a palette reference", e -> e.putString("palette", "minecraft:trim/gold"));
		rejectsEntry(helper, "0 materials", e -> e.getCompound("palette").put("composition", mix(0)));
		rejectsEntry(helper, "17 materials", e -> e.getCompound("palette").put("composition", mix(DustComposition.MAX_MATERIALS + 1)));
		rejectsEntry(helper, "9 parts", e -> {
			ListTag parts = new ListTag();
			for (int i = 0; i <= JournalEntry.MAX_PARTS; i++) {
				parts.add(net.minecraft.nbt.StringTag.valueOf("minecraft:p" + i));
			}
			e.put("parts", parts);
		});
		rejectsEntry(helper, "65 params", e -> {
			CompoundTag params = new CompoundTag();
			for (int i = 0; i <= 64; i++) {
				params.putDouble("p" + i, 1);
			}
			e.put("params", params);
		});
		// NBT that declares far more than it holds, and nesting past the reader's depth: refused before any allocation.
		rejects(helper, SaveSharedDustPayload.TYPE, "list of 2^30", b -> {
			b.writeBytes(new byte[] {Tag.TAG_COMPOUND, 0, 0, Tag.TAG_LIST, 0, 1, 'v', Tag.TAG_COMPOUND});
			b.writeInt(1 << 30);
		});
		rejects(helper, SaveSharedDustPayload.TYPE, "byte array of 2^30", b -> {
			b.writeBytes(new byte[] {Tag.TAG_COMPOUND, 0, 0, Tag.TAG_BYTE_ARRAY, 0, 1, 'v'});
			b.writeInt(1 << 30);
		});
		rejects(helper, SaveSharedDustPayload.TYPE, "100000 nested compounds", b -> {
			b.writeBytes(new byte[] {Tag.TAG_COMPOUND, 0, 0});
			for (int i = 0; i < 100_000; i++) {
				b.writeBytes(new byte[] {Tag.TAG_COMPOUND, 0, 1, 'v'});
			}
		});
		cases++;
		helper.assertTrue(DustComposition.create(many()).result().isEmpty(), "create took 17 materials");
		garbage(helper, SaveSharedDustPayload.TYPE, "journal_paste codec", 100);
		done(helper, "SaveSharedDust (codec) + dust mix");
	}

	private static Map<ResourceKey<TrimMaterial>, Integer> many() {
		Map<ResourceKey<TrimMaterial>, Integer> many = new java.util.HashMap<>();
		for (int i = 0; i <= DustComposition.MAX_MATERIALS; i++) {
			many.put(ResourceKey.create(Registries.TRIM_MATERIAL, new ResourceLocation("m" + i)), 1);
		}
		return many;
	}

	// ---- station: WriteDesign ----

	private static TrimDesign design() {
		return new TrimDesign(Optional.of("Fuzz"), Cells.empty().with(22, 24, Cells.DRAWN).with(12, 10, Cells.pinned(3)), Cells.empty());
	}

	private static TrimmingStationMenu station(GameTestHelper helper, ServerPlayer player, ItemStack input) {
		TrimmingStationMenu menu = new TrimmingStationMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), BlockPos.ZERO));
		player.containerMenu = menu;
		menu.getSlot(TrimmingStationMenu.INPUT_SLOT).set(input);
		return menu;
	}

	private static byte[] deflate(byte[] raw) {
		Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
		deflater.setInput(raw);
		deflater.finish();
		byte[] out = new byte[raw.length / 100 + 1024];
		int length = deflater.deflate(out);
		deflater.end();
		return java.util.Arrays.copyOf(out, length);
	}

	/** WriteDesign as its codec frames it: an optional name and the base64 of the compressed cells. */
	private static void writePayload(FriendlyByteBuf b, String name, byte[] compressed) {
		CompoundTag design = new CompoundTag();
		if (name != null) {
			design.putString("name", name);
		}
		design.putString("cells", Base64.getEncoder().encodeToString(compressed));
		wrapped(b, design);
	}

	@SharedTest
	public void writeDesignRejectsHostileStationStates(GameTestHelper helper) {
		cases = 0;
		TrimDesign good = design();
		TrimDesign badCell = new TrimDesign(Optional.empty(), Cells.empty().with(22, 24, Cells.DRAWN).with(12, 10, 10), Cells.empty());
		TrimDesign longName = new TrimDesign(Optional.of("x".repeat(33)), good.layer1(), Cells.empty());
		TrimDesign hugeName = new TrimDesign(Optional.of("y".repeat(100_000)), good.layer1(), Cells.empty());
		for (TrimDesign hostile : List.of(badCell, longName, hugeName)) {
			ServerPlayer player = Knows.player(helper);
			TrimmingStationMenu menu = station(helper, player, new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 4));
			List<ItemStack> before = items(player);
			run(helper, "write hostile design", () -> helper.assertTrue(DesignWriter.handle(player, hostile, 100) == Result.INVALID, "not INVALID"));
			sameItems(helper, before, player, "write invalid design");
			helper.assertTrue(menu.getOutput().isEmpty(), "output filled");
		}
		// Control characters and section signs within the length cap: accepted but cleaned, never stored raw.
		ServerPlayer cleaner = Knows.player(helper);
		TrimmingStationMenu cleanMenu = station(helper, cleaner, new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 2));
		run(helper, "write junk name", () -> DesignWriter.handle(cleaner, new TrimDesign(Optional.of("\u00a74A\u0000\nB"), good.layer1(), Cells.empty()), 100));
		TrimDesign stored = TrimsGaloreComponents.DESIGN.get(cleanMenu.getOutput());
		helper.assertTrue(stored != null && stored.name().orElse("").equals("4AB"), "stored name (section sign dropped, the 4 stays): " + (stored == null ? null : stored.name()));

		// No station menu open (the player's own menu, a closed station, a wrong menu type).
		ServerPlayer none = Knows.player(helper);
		List<ItemStack> none0 = items(none);
		run(helper, "write with no menu", () -> helper.assertTrue(DesignWriter.handle(none, good, 100) == Result.NOT_OPEN, "not NOT_OPEN"));
		sameItems(helper, none0, none, "write with no menu");
		ServerPlayer tuner = Knows.player(helper);
		tuner.containerMenu = new DustTunerMenu(1, tuner.getInventory(), ContainerLevelAccess.NULL);
		run(helper, "write in a tuner", () -> helper.assertTrue(DesignWriter.handle(tuner, good, 100) == Result.NOT_OPEN, "not NOT_OPEN"));

		// No template, a wrong item, an empty input, a full output.
		for (ItemStack input : List.of(ItemStack.EMPTY, new ItemStack(Items.PAPER, 64), new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get(), 9))) {
			ServerPlayer player = Knows.player(helper);
			station(helper, player, input);
			List<ItemStack> before = items(player);
			run(helper, "write input " + input, () -> helper.assertTrue(DesignWriter.handle(player, good, 100) == Result.NO_TEMPLATE, "not NO_TEMPLATE"));
			sameItems(helper, before, player, "write with input " + input);
		}
		ServerPlayer full = Knows.player(helper);
		TrimmingStationMenu fullMenu = station(helper, full, new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 3));
		fullMenu.getSlot(TrimmingStationMenu.OUTPUT_SLOT).set(new ItemStack(Items.STONE));
		List<ItemStack> fullBefore = items(full);
		run(helper, "write with full output", () -> helper.assertTrue(DesignWriter.handle(full, good, 100) == Result.OUTPUT_FULL, "not OUTPUT_FULL"));
		sameItems(helper, fullBefore, full, "write with full output");

		// Two writes inside the cooldown: the second changes nothing, including the tick it would restart.
		ServerPlayer spam = Knows.player(helper);
		TrimmingStationMenu spamMenu = station(helper, spam, new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE.get(), 5));
		run(helper, "first write", () -> helper.assertTrue(DesignWriter.handle(spam, good, 1000) == Result.WRITTEN, "first write refused"));
		spamMenu.getSlot(TrimmingStationMenu.OUTPUT_SLOT).set(ItemStack.EMPTY);
		List<ItemStack> spamBefore = items(spam);
		for (int tick : new int[] {1000, 1001, 1019}) {
			run(helper, "write in cooldown at " + tick, () -> helper.assertTrue(DesignWriter.handle(spam, good, tick) == Result.COOLDOWN, "not COOLDOWN at " + tick));
			sameItems(helper, spamBefore, spam, "write in cooldown at " + tick);
		}
		run(helper, "write after cooldown", () -> helper.assertTrue(DesignWriter.handle(spam, good, 1020) == Result.WRITTEN, "refused after the cooldown"));
		done(helper, "WriteDesign (handler)");
	}

	@SharedTest
	public void writeDesignCodecRejectsOversizedAndBombedBuffers(GameTestHelper helper) {
		cases = 0;
		Payload.Type<WriteDesignPayload> codec = WriteDesignPayload.TYPE;
		byte[] valid = design().compress();
		FriendlyByteBuf good = buf();
		writePayload(good, "Fuzz", valid);
		helper.assertTrue(codec.read().apply(good).design().name().equals(Optional.of("Fuzz")), "setup: the good design does not read");
		rejects(helper, codec, "4097-byte payload", b -> writePayload(b, null, new byte[TrimDesign.MAX_COMPRESSED_BYTES + 1]));
		rejects(helper, codec, "48 KiB payload", b -> writePayload(b, null, new byte[48_000])); // near NBT's string limit
		rejects(helper, codec, "not base64", b -> { CompoundTag t = new CompoundTag(); t.putString("cells", "!!!"); wrapped(b, t); });
		rejects(helper, codec, "no cells", b -> wrapped(b, new CompoundTag()));
		rejects(helper, codec, "name 33 chars", b -> writePayload(b, "x".repeat(33), valid));
		rejects(helper, codec, "name 60000 chars", b -> writePayload(b, "x".repeat(60_000), valid));
		rejects(helper, codec, "empty buffer", b -> { });
		rejects(helper, codec, "no tag", b -> b.writeByte(0));
		rejects(helper, codec, "truncated tag", b -> b.writeByte(Tag.TAG_COMPOUND));
		// Decompression bombs: small compressed, huge inflated (never inflated past the design's raw size).
		byte[] bomb = deflate(new byte[3_000_000]);
		helper.assertTrue(bomb.length <= TrimDesign.MAX_COMPRESSED_BYTES, "setup: bomb is " + bomb.length + " bytes, over the wire cap");
		rejects(helper, codec, "3 MB zero bomb", b -> writePayload(b, null, bomb));
		byte[] bigger = deflate(new byte[40_000_000]);
		rejects(helper, codec, "40 MB zero bomb (" + bigger.length + " bytes)", b -> writePayload(b, null, bigger));
		helper.assertTrue(TrimDesign.fromCompressed(Optional.empty(), bomb).result().isEmpty(), "fromCompressed took the bomb");
		// Truncated, garbled and padded streams.
		rejects(helper, codec, "truncated deflate", b -> writePayload(b, null, java.util.Arrays.copyOf(valid, valid.length / 2)));
		rejects(helper, codec, "one byte", b -> writePayload(b, null, new byte[] {0x78}));
		rejects(helper, codec, "zero bytes", b -> writePayload(b, null, new byte[0]));
		rejects(helper, codec, "not deflate", b -> writePayload(b, null, new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10}));
		byte[] padded = java.util.Arrays.copyOf(valid, valid.length + 16);
		rejects(helper, codec, "valid + trailing bytes", b -> writePayload(b, null, padded));
		byte[] flipped = valid.clone();
		flipped[flipped.length / 2] ^= (byte) 0xFF;
		rejects(helper, codec, "bit-flipped deflate", b -> writePayload(b, null, flipped));
		byte[] noise = new byte[2 * Cells.PACKED_BYTES];
		java.util.Arrays.fill(noise, (byte) 0xAA); // cell values 10: right size, not valid cells
		byte[] invalidCells = deflate(noise);
		rejects(helper, codec, "right size, cell value 10", b -> writePayload(b, null, invalidCells));
		garbage(helper, codec, "WriteDesign codec", 120);
		done(helper, "WriteDesign (codec)");
	}

	// ---- tuner ----

	private static final List<Integer> SHADES = List.of(0xFF101010, 0xFF202020, 0xFF303030, 0xFF404040, 0xFF505050, 0xFF606060, 0xFF707070, 0xFF808080);

	/** A fresh survival player (own cooldown) at a tuner whose dust slot holds {@code dust}; the block is placed so the menu is valid. */
	private static DustTunerMenu tuner(GameTestHelper helper, ServerPlayer player, ItemStack dust) {
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		BlockPos pos = new BlockPos(2, 2, 2);
		helper.setBlock(pos, DustTuners.BLOCK.get());
		DustTunerMenu menu = new DustTunerMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
		player.containerMenu = menu;
		menu.setSlotItem(DustTunerMenu.DUST_SLOT, dust);
		player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
		return menu;
	}

	private static ItemStack aDust() {
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get(), 3);
		TrimsGaloreComponents.DUST.set(dust, DustComposition.of(TrimMaterials.GOLD));
		return dust;
	}

	private record Send(String what, int containerId, List<Integer> shades, int count) {
	}

	@SharedTest
	public void tunerCraftAndModifyRejectHostileInput(GameTestHelper helper) {
		cases = 0;
		List<Integer> seven = SHADES.subList(0, 7);
		List<Integer> nine = new ArrayList<>(SHADES);
		nine.add(0xFF000000);
		List<Integer> clear = new ArrayList<>(SHADES);
		clear.set(3, 0x00FFFFFF);
		List<Integer> half = new ArrayList<>(SHADES);
		half.set(0, 0x80FFFFFF);
		List<Integer> hugeList = java.util.Collections.nCopies(10_000, 0xFF000000);
		List<Send> sends = List.of(
			new Send("wrong id 0", 0, SHADES, 1), new Send("wrong id 2", 2, SHADES, 1), new Send("id -1", -1, SHADES, 1),
			new Send("id MAX", Integer.MAX_VALUE, SHADES, 1), new Send("id MIN", Integer.MIN_VALUE, SHADES, 1),
			new Send("count 0", 1, SHADES, 0), new Send("count -1", 1, SHADES, -1), new Send("count 9", 1, SHADES, 9),
			new Send("count 65", 1, SHADES, 65), new Send("count MAX", 1, SHADES, Integer.MAX_VALUE), new Send("count MIN", 1, SHADES, Integer.MIN_VALUE),
			new Send("no shades", 1, List.of(), 1), new Send("7 shades", 1, seven, 1), new Send("9 shades", 1, nine, 1),
			new Send("10000 shades", 1, hugeList, 1), new Send("transparent shade", 1, clear, 1), new Send("half-alpha shade", 1, half, 1),
			new Send("all zero", 1, java.util.Collections.nCopies(8, 0), 1), new Send("everything wrong", -7, hugeList, Integer.MIN_VALUE),
			new Send("valid, nothing to pay with", 1, SHADES, 1));
		for (Send send : sends) {
			for (boolean craft : new boolean[] {true, false}) {
				ServerPlayer player = Knows.player(helper);
				DustTunerMenu menu = tuner(helper, player, aDust());
				List<ItemStack> before = items(player);
				run(helper, (craft ? "craft " : "modify ") + send.what(), () -> {
					Function<DustTunerMenu, DustTuner.Result> action = craft
						? m -> DustTuner.craft(player, m, send.shades(), TunerSettings.NONE, send.count())
						: m -> DustTuner.modify(player, m, send.shades(), TunerSettings.NONE);
					DustTuner.handle(player, send.containerId(), action);
				});
				sameItems(helper, before, player, (craft ? "craft " : "modify ") + send.what());
				helper.assertTrue(menu.getSlotItem(DustTunerMenu.OUTPUT_SLOT).isEmpty(), send.what() + ": output filled");
			}
		}
		// A stale or missing menu: the player's own menu, a closed tuner (menu swapped), a tuner whose block is gone.
		ServerPlayer own = Knows.player(helper);
		List<ItemStack> ownBefore = items(own);
		run(helper, "craft with no menu", () -> DustTuner.handle(own, 1, m -> DustTuner.craft(own, m, SHADES, TunerSettings.NONE, 1)));
		sameItems(helper, ownBefore, own, "no menu");
		ServerPlayer gone = Knows.player(helper);
		tuner(helper, gone, aDust());
		helper.setBlock(new BlockPos(2, 2, 2), net.minecraft.world.level.block.Blocks.AIR);
		List<ItemStack> goneBefore = items(gone);
		run(helper, "craft at a removed tuner", () -> DustTuner.handle(gone, 1, m -> DustTuner.craft(gone, m, SHADES, TunerSettings.NONE, 1)));
		sameItems(helper, goneBefore, gone, "removed tuner");
		// Modify with no dust in the slot.
		ServerPlayer empty = Knows.player(helper);
		DustTunerMenu emptyMenu = tuner(helper, empty, ItemStack.EMPTY);
		List<ItemStack> emptyBefore = items(empty);
		run(helper, "modify with no dust", () -> DustTuner.handle(empty, 1, m -> DustTuner.modify(empty, m, SHADES, TunerSettings.NONE)));
		sameItems(helper, emptyBefore, empty, "modify with no dust");
		helper.assertTrue(emptyMenu.getSlotItem(DustTunerMenu.DUST_SLOT).isEmpty(), "dust slot filled");
		// Spam: a second action inside the cooldown does nothing either.
		ServerPlayer spam = Knows.player(helper);
		tuner(helper, spam, aDust());
		DustTuner.handle(spam, 1, m -> DustTuner.craft(spam, m, SHADES, TunerSettings.NONE, 1));
		List<ItemStack> spamBefore = items(spam);
		run(helper, "craft in cooldown", () -> DustTuner.handle(spam, 1, m -> DustTuner.craft(spam, m, SHADES, TunerSettings.NONE, 1)));
		sameItems(helper, spamBefore, spam, "craft in cooldown");
		done(helper, "TunerPayloads.Craft + Modify (handler)");
	}

	@SharedTest
	public void tunerLayoutRejectsHostileInput(GameTestHelper helper) {
		cases = 0;
		List<Item> tooMany = new ArrayList<>(java.util.Collections.nCopies(200, Items.DIAMOND));
		List<List<Item>> hostile = List.of(
			tooMany, java.util.Collections.nCopies(2, Items.DIAMOND), java.util.Collections.nCopies(2, Items.COAL),
			List.of(Items.AIR), List.of(Items.DIAMOND, Items.AIR),
			java.util.Collections.nCopies(DustTunerMenu.INGREDIENT_SLOTS + 1, Items.DIAMOND));
		for (int id : new int[] {1, 0, 2, -1, Integer.MAX_VALUE}) {
			for (List<Item> items : hostile) {
				ServerPlayer player = Knows.player(helper);
				DustTunerMenu menu = tuner(helper, player, aDust());
				menu.getSlot(DustTunerMenu.INGREDIENT_START).set(new ItemStack(Items.DIAMOND, 7));
				List<ItemStack> before = items(player);
				List<Item> sentBefore = List.copyOf(menu.layoutItems());
				run(helper, "layout id " + id + " items " + items.size(), () -> DustTuner.handleLayout(player, id, items));
				helper.assertTrue(menu.layoutItems().equals(sentBefore), "layout changed (id " + id + ", " + items.size() + " items): " + menu.layoutItems());
				sameItems(helper, before, player, "layout id " + id + " items " + items.size());
			}
		}
		// Any real item is a plausible bill row (the slot then takes that item): such a layout may move the player's own stacks but never loses or makes one.
		for (List<Item> odd : List.of(List.of(Items.BEDROCK), List.of(Items.COMMAND_BLOCK, Items.BARRIER, Items.DEBUG_STICK))) {
			ServerPlayer player = Knows.player(helper);
			DustTunerMenu menu = tuner(helper, player, aDust());
			menu.getSlot(DustTunerMenu.INGREDIENT_START).set(new ItemStack(Items.DIAMOND, 7));
			Map<Item, Integer> before = totals(player);
			run(helper, "layout of odd items " + odd.size(), () -> DustTuner.handleLayout(player, 1, odd));
			helper.assertTrue(totals(player).equals(before), "odd layout changed the item totals: " + totals(player) + " vs " + before);
		}
		ServerPlayer none = Knows.player(helper);
		List<ItemStack> noneBefore = items(none);
		run(helper, "layout with no menu", () -> DustTuner.handleLayout(none, 1, List.of(Items.DIAMOND)));
		sameItems(helper, noneBefore, none, "layout with no menu");
		Payload.Type<TunerPayloads.Layout> codec = TunerPayloads.Layout.TYPE;
		rejects(helper, codec, "Layout list 10000", b -> { b.writeVarInt(1); b.writeVarInt(10_000); b.writeBytes(new byte[64]); });
		rejects(helper, codec, "Layout list 2^30", b -> { b.writeVarInt(1); b.writeVarInt(1 << 30); });
		rejects(helper, codec, "Layout list -1", b -> { b.writeVarInt(1); b.writeVarInt(-1); });
		rejects(helper, codec, "Layout unknown item id", b -> { b.writeVarInt(1); b.writeVarInt(1); b.writeVarInt(1_000_000); });
		rejects(helper, codec, "Layout negative item id", b -> { b.writeVarInt(1); b.writeVarInt(1); b.writeVarInt(-3); });
		rejects(helper, codec, "Layout empty", b -> { });
		garbage(helper, codec, "Layout codec", 80);
		done(helper, "TunerPayloads.Layout");
	}

	private static void shades(FriendlyByteBuf b) {
		b.writeVarInt(1);
		b.writeVarInt(8);
		for (int i = 0; i < 8; i++) {
			b.writeInt(0xFF000000);
		}
	}

	@SharedTest
	public void tunerCraftAndModifyCodecsRejectOversizedAndGarbageBuffers(GameTestHelper helper) {
		cases = 0;
		for (Payload.Type<?> codec : List.of(TunerPayloads.Craft.TYPE, TunerPayloads.Modify.TYPE)) {
			String what = codec == TunerPayloads.Craft.TYPE ? "Craft" : "Modify";
			rejects(helper, codec, what + " 9 shades", b -> { b.writeVarInt(1); b.writeVarInt(9); for (int i = 0; i < 9; i++) { b.writeInt(0xFF000000); } });
			rejects(helper, codec, what + " shades 2^30", b -> { b.writeVarInt(1); b.writeVarInt(1 << 30); });
			rejects(helper, codec, what + " shades -1", b -> { b.writeVarInt(1); b.writeVarInt(-1); });
			rejects(helper, codec, what + " truncated shades", b -> { b.writeVarInt(1); b.writeVarInt(8); b.writeInt(0xFF000000); });
			rejects(helper, codec, what + " empty", b -> { });
			rejects(helper, codec, what + " id only", b -> b.writeVarInt(1));
			garbage(helper, codec, what + " codec", 100);
		}
		// Valid shades but a bad settings tail (an unknown style, a params list that is not one).
		rejects(helper, TunerPayloads.Craft.TYPE, "Craft unknown style", b -> {
			shades(b); b.writeBoolean(true); b.writeResourceLocation(new ResourceLocation("nope", "gone")); b.writeBoolean(false); b.writeBoolean(false); b.writeVarInt(1); });
		rejects(helper, TunerPayloads.Craft.TYPE, "Craft params that are no tag", b -> {
			shades(b); b.writeBoolean(false); b.writeBoolean(false); b.writeBoolean(true); b.writeByte(0); b.writeVarInt(1); });
		rejects(helper, TunerPayloads.Modify.TYPE, "Modify no tail", PayloadFuzzGameTests::shades);
		done(helper, "TunerPayloads.Craft + Modify (codec)");
	}

	// ---- every type: framing and size ----

	/** Every client-to-server payload, one small valid value each, in registration order. */
	static List<Payload> everyServerbound() {
		return List.of(new SaveHeldDustPayload(), new SaveSharedDustPayload(JournalEntry.CODEC.parse(NbtOps.INSTANCE, entryTag()).result().orElseThrow()),
			new RenameJournalEntryPayload(0, "A"), new DeleteJournalEntryPayload(0), new RenameJournalDesignPayload(0, "A"),
			new DeleteJournalDesignPayload(0), new WriteDesignPayload(design()), new TunerPayloads.Craft(1, SHADES, TunerSettings.NONE, 1),
			new TunerPayloads.Modify(1, SHADES, TunerSettings.NONE), new TunerPayloads.Layout(1, List.of(Items.DIAMOND)));
	}

	@SuppressWarnings("unchecked")
	static FriendlyByteBuf encoded(Payload payload) {
		FriendlyByteBuf out = buf();
		((Payload.Type<Payload>) payload.type()).write().accept(out, payload);
		return out;
	}

	/** A byte too many: nothing applied, and the sender is disconnected, as a malformed payload does on 26.3. */
	@SharedTest
	public void trailingBytesApplyNothingAndDisconnect(GameTestHelper helper) {
		cases = 0;
		for (Payload payload : everyServerbound()) {
			String what = payload.type().id().getPath();
			ServerPlayer player = Knows.player(helper);
			JournalData before = journalPlayer(helper, player);
			boolean[] handled = {false};
			receive(payload.type(), encoded(payload), player, handled);
			helper.assertTrue(handled[0], what + ": the exact bytes were not handled");
			handled[0] = false;
			FriendlyByteBuf padded = encoded(payload);
			padded.writeByte(0);
			receive(payload.type(), padded, player, handled);
			cases++;
			helper.assertTrue(!handled[0], what + ": handled with a byte over");
			helper.assertTrue(!player.connection.isAcceptingMessages(), what + ": not disconnected");
			helper.assertTrue(padded.refCnt() == 0, what + ": the copy was not released");
			helper.assertTrue(Journal.data(player).equals(before), what + ": journal changed");
		}
		done(helper, "framing");
	}

	private static <T extends Payload> void receive(Payload.Type<T> type, FriendlyByteBuf data, ServerPlayer player, boolean[] handled) {
		Payload.receive(type, data, player, (payload, sender) -> handled[0] = true);
	}

	/** The largest the client can make of each fits vanilla's serverbound limit (Forge adds one id byte). */
	@SharedTest
	public void everyServerboundPayloadFitsItsPacket(GameTestHelper helper) {
		cases = 0;
		String longName = "\u4e00".repeat(TrimDesign.MAX_NAME_LENGTH);
		ResourceLocation longId = new ResourceLocation("a".repeat(32), "b".repeat(64));
		Map<ResourceKey<TrimMaterial>, Integer> weights = new java.util.HashMap<>();
		for (int i = 0; i < DustComposition.MAX_MATERIALS; i++) {
			weights.put(ResourceKey.create(Registries.TRIM_MATERIAL, new ResourceLocation(longId + "_" + i)),
				i == 0 ? DustComposition.TOTAL - 52 * (DustComposition.MAX_MATERIALS - 1) : 52);
		}
		PaletteSource blend = new PaletteSource.Blend(DustComposition.create(weights).getOrThrow(false, e -> {
		}));
		Random random = new Random(1);
		Cells l1 = Cells.empty();
		Cells l2 = Cells.empty();
		for (int x = 0; x < Cells.WIDTH; x++) {
			for (int y = 0; y < Cells.HEIGHT; y++) {
				l1 = l1.with(x, y, random.nextInt(Cells.MAX_VALUE + 1));
				l2 = l2.with(x, y, random.nextInt(Cells.MAX_VALUE + 1));
			}
		}
		List<Item> items = java.util.Collections.nCopies(io.github.mackle449.trimsgalore.tuner.TunerBill.MAX_ROWS,
			BuiltInRegistries.ITEM.byId(BuiltInRegistries.ITEM.size() - 1));
		List<Payload> worst = new ArrayList<>(List.of(new SaveHeldDustPayload(), new RenameJournalEntryPayload(Integer.MAX_VALUE, longName),
			new DeleteJournalEntryPayload(Integer.MAX_VALUE), new RenameJournalDesignPayload(Integer.MAX_VALUE, longName),
			new DeleteJournalDesignPayload(Integer.MAX_VALUE), new WriteDesignPayload(new TrimDesign(Optional.of(longName), l1, l2)),
			new TunerPayloads.Layout(Integer.MAX_VALUE, items)));
		var styles = helper.getLevel().registryAccess().registryOrThrow(TrimStyle.KEY);
		styles.holders().forEach(style -> {
			Map<String, StyleParams.Value> values = new java.util.TreeMap<>();
			style.value().params().forEach((name, spec) -> values.put(name, largest(spec)));
			Optional<StyleParams> params = values.isEmpty() ? Optional.empty() : Optional.of(new StyleParams(values));
			TunerSettings settings = new TunerSettings(Optional.of(style), true, params);
			worst.add(new TunerPayloads.Craft(Integer.MAX_VALUE, SHADES, settings, Integer.MAX_VALUE));
			worst.add(new TunerPayloads.Modify(Integer.MAX_VALUE, SHADES, settings));
			worst.add(new SaveSharedDustPayload(new JournalEntry(longName, blend, Optional.of(style.key().location()), true,
				java.util.Collections.nCopies(JournalEntry.MAX_PARTS, longId), Optional.of(longId), params)));
		});
		java.util.Set<Object> types = new java.util.HashSet<>();
		int largest = 0;
		for (Payload payload : worst) {
			int bytes = encoded(payload).readableBytes();
			types.add(payload.type());
			largest = Math.max(largest, bytes);
			cases++;
			helper.assertTrue(bytes + 1 <= 32767, payload.type().id() + " can take " + bytes + " bytes");
		}
		helper.assertTrue(types.size() == everyServerbound().size(), "types measured: " + types.size());
		io.github.mackle449.trimsgalore.TrimsGalore.LOGGER.info("payload-fuzz: largest serverbound payload is {} bytes", largest);
		done(helper, "sizes");
	}

	private static StyleParams.Value largest(StyleParamSpec spec) {
		if (spec.type().pairs()) {
			return spec.clampPairs(new StyleParams.Value.Pairs(java.util.Collections.nCopies((int) spec.max(), new StyleParams.Value.Pair(1.5, 1, 1.0, 1.0))));
		}
		return spec.type() == StyleParamSpec.Type.ENUM
			? new StyleParams.Value.Text(spec.values().stream().max(java.util.Comparator.comparingInt(String::length)).orElseThrow())
			: new StyleParams.Value.Num(spec.max());
	}
}
