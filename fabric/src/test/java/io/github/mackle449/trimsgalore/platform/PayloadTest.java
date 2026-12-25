package io.github.mackle449.trimsgalore.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mojang.serialization.Lifecycle;
import java.util.Collections;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import io.github.mackle449.trimsgalore.tuner.TunerSettings;
import io.github.mackle449.trimsgalore.tuner.TunerPayloads;
import io.github.mackle449.trimsgalore.tuner.TunerBill;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.station.WriteDesignPayload;
import io.github.mackle449.trimsgalore.pricing.PricingDataPayload;
import io.github.mackle449.trimsgalore.pricing.Pigment;
import io.github.mackle449.trimsgalore.pricing.DustTuning;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevelsPayload;
import io.github.mackle449.trimsgalore.knowledge.KnowledgeLevels;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.grindstone.ShardRulesPayload;
import io.github.mackle449.trimsgalore.config.ConfigSyncPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.DeleteJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.RenameJournalDesignPayload;
import io.github.mackle449.trimsgalore.journal.RenameJournalEntryPayload;
import io.github.mackle449.trimsgalore.journal.SaveHeldDustPayload;
import io.github.mackle449.trimsgalore.journal.SaveSharedDustPayload;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Each payload survives its own wire form, and refuses on read what 1.21.1's stream codec refused. */
class PayloadTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}

	private static <T extends Payload> T roundTrip(Payload.Type<T> type, T payload) {
		FriendlyByteBuf buf = buffer();
		type.write().accept(buf, payload);
		T read = type.read().apply(buf);
		assertEquals(0, buf.readableBytes(), type.id().toString());
		return read;
	}

	private static <T extends Payload> void same(Payload.Type<T> type, T payload) {
		assertEquals(payload, roundTrip(type, payload));
	}

	private static void refused(Payload.Type<?> type, FriendlyByteBuf buf) {
		assertThrows(RuntimeException.class, () -> type.read().apply(buf));
	}

	private static JournalEntry entry(Optional<StyleParams> params) {
		return new JournalEntry("Sun", new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)),
			Optional.of(new ResourceLocation("trimsgalore", "pulsing")), true, List.of(new ResourceLocation("gold_ingot")),
			Optional.empty(), params);
	}

	private static StyleParams numbers(int count) {
		return new StyleParams(IntStream.range(0, count).boxed()
			.collect(Collectors.toMap(i -> "p" + i, i -> new StyleParams.Value.Num(i))));
	}

	@Test
	void plainPayloads() {
		same(ConfigSyncPayload.TYPE, new ConfigSyncPayload(true, false, true, false, true));
		same(DeleteJournalEntryPayload.TYPE, new DeleteJournalEntryPayload(3));
		same(DeleteJournalDesignPayload.TYPE, new DeleteJournalDesignPayload(31));
		same(RenameJournalEntryPayload.TYPE, new RenameJournalEntryPayload(2, "x".repeat(64)));
		same(RenameJournalDesignPayload.TYPE, new RenameJournalDesignPayload(0, "Moon"));
		same(SaveHeldDustPayload.TYPE, new SaveHeldDustPayload());
		for (Payload.Type<?> type : List.of(RenameJournalEntryPayload.TYPE, RenameJournalDesignPayload.TYPE)) {
			FriendlyByteBuf longName = buffer();
			longName.writeVarInt(0);
			longName.writeUtf("x".repeat(65));
			refused(type, longName);
		}
	}

	@Test
	void sharedDust() {
		same(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.empty())));
		same(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.of(numbers(64)))));
		assertThrows(RuntimeException.class,
			() -> roundTrip(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(entry(Optional.of(numbers(65))))));
		assertThrows(RuntimeException.class, () -> roundTrip(SaveSharedDustPayload.TYPE, new SaveSharedDustPayload(
			entry(Optional.of(new StyleParams(Map.of("x".repeat(65), new StyleParams.Value.Num(1))))))));
		FriendlyByteBuf huge = buffer();
		CompoundTag tag = new CompoundTag();
		tag.putByteArray("v", new byte[3_000_000]);
		huge.writeNbt(tag);
		refused(SaveSharedDustPayload.TYPE, huge);
	}

	private static RegistryAccess styles() {
		MappedRegistry<TrimStyle> registry = new MappedRegistry<>(TrimStyle.KEY, Lifecycle.stable());
		Registry.register(registry, TrimsGalore.id("slime"), new TrimStyle(Ingredient.of(Items.SLIME_BALL), new StyleEffect.Slime(),
			Component.literal("Slime"), Optional.empty(), Map.of()));
		registry.freeze();
		return new RegistryAccess.ImmutableRegistryAccess(List.of(registry));
	}

	@Test
	void tuner() {
		RegistryAccess registries = styles();
		RegistryView.client(() -> registries);
		try {
			Holder<TrimStyle> slime = registries.registryOrThrow(TrimStyle.KEY)
				.getHolder(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id("slime"))).orElseThrow();
			List<Integer> shades = List.of(-1, -2, -3, -4, -5, -6, -7, -8);
			TunerSettings styled = new TunerSettings(Optional.of(slime), true, Optional.of(numbers(2)));
			same(TunerPayloads.Craft.TYPE, new TunerPayloads.Craft(7, shades, styled, 8));
			same(TunerPayloads.Modify.TYPE, new TunerPayloads.Modify(7, shades, TunerSettings.NONE));
			same(TunerPayloads.Layout.TYPE, new TunerPayloads.Layout(3, Collections.nCopies(TunerBill.MAX_ROWS, Items.DIAMOND)));
			assertThrows(RuntimeException.class, () -> roundTrip(TunerPayloads.Layout.TYPE,
				new TunerPayloads.Layout(3, Collections.nCopies(TunerBill.MAX_ROWS + 1, Items.DIAMOND))));
			assertThrows(RuntimeException.class, () -> roundTrip(TunerPayloads.Modify.TYPE,
				new TunerPayloads.Modify(7, Collections.nCopies(9, -1), TunerSettings.NONE)));
			assertThrows(RuntimeException.class, () -> roundTrip(TunerPayloads.Modify.TYPE, new TunerPayloads.Modify(7, shades,
				new TunerSettings(Optional.of(slime), false, Optional.of(numbers(65))))));
			// A style this game lacks is refused on read, as 1.21.1's holder codec does.
			FriendlyByteBuf unknown = buffer();
			unknown.writeVarInt(7);
			unknown.writeVarInt(0);
			unknown.writeBoolean(true);
			unknown.writeResourceLocation(TrimsGalore.id("nope"));
			refused(TunerPayloads.Modify.TYPE, unknown);
		} finally {
			RegistryView.client(() -> null);
		}
	}

	@Test
	void writtenDesign() {
		TrimDesign design = new TrimDesign(Optional.of("Sample"), Cells.empty().with(10, 10, Cells.DRAWN), Cells.empty());
		same(WriteDesignPayload.TYPE, new WriteDesignPayload(design));
		// Refused on write (nothing drawn) and on read (cells past the payload cap).
		assertThrows(RuntimeException.class,
			() -> roundTrip(WriteDesignPayload.TYPE, new WriteDesignPayload(TrimDesign.of(Cells.empty(), Cells.empty()))));
		CompoundTag cells = new CompoundTag();
		cells.putString("cells", "A".repeat(TrimDesign.MAX_COMPRESSED_BYTES * 2 + 4));
		CompoundTag tag = new CompoundTag();
		tag.put("v", cells);
		FriendlyByteBuf buf = buffer();
		buf.writeNbt(tag);
		refused(WriteDesignPayload.TYPE, buf);
	}

	@Test
	void serverData() {
		Pigment gold = new Pigment(new ResourceLocation("gold"), Collections.nCopies(Pigment.SHADES, new Pigment.Lab(0.8, 0.01, 0.1)));
		same(ShardRulesPayload.TYPE, new ShardRulesPayload(new ShardRules(2, 3, 64)));
		same(PricingDataPayload.TYPE, new PricingDataPayload(List.of(gold), DustTuning.DEFAULT, true));
		same(KnowledgeLevelsPayload.TYPE,
			new KnowledgeLevelsPayload(new KnowledgeLevels(Optional.of(6), Optional.empty(), Map.of(TrimsGalore.id("dust_tuner"), 3))));
	}
}
