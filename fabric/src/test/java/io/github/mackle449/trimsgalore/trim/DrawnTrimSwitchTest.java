package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.config.TrimsGaloreConfig;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.armortrim.TrimPattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Which trims {@link TrimResolver} hides under the two drawn-trim switches. */
class DrawnTrimSwitchTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@AfterEach
	void restore() {
		flags(true, true);
	}

	private static void flags(boolean server, boolean player) {
		TrimsGaloreConfig.setSynced(false, true, true, true, server);
		TrimResolver.setShowDrawnTrims(player);
	}

	private static PatternSource drawn() {
		return new PatternSource.Design(new TrimDesign(Optional.empty(), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty()));
	}

	@Test
	void eitherSwitchHidesADrawing() {
		assertFalse(TrimResolver.hidden(drawn(), null));
		flags(false, true);
		assertTrue(TrimResolver.hidden(drawn(), null));
		flags(true, false);
		assertTrue(TrimResolver.hidden(drawn(), null));
		assertTrue(TrimResolver.hidden(drawn(), CustomData.EMPTY));
	}

	@Test
	void vanillaPatternsAlwaysShow() {
		flags(false, false);
		assertFalse(TrimResolver.hidden(new PatternSource.Vanilla(
			Holder.direct(new TrimPattern(TrimsGalore.id("any"), Items.AIR.builtInRegistryHolder(), Component.empty(), false))), null));
	}

	@Test
	void thePreviewMarkBeatsThePlayerSwitchButNotTheServers() {
		flags(true, false);
		assertFalse(TrimResolver.hidden(drawn(), TrimResolver.PREVIEW));
		CompoundTag forged = new CompoundTag();
		forged.putString("trimsgalore:preview", "guess");
		assertTrue(TrimResolver.hidden(drawn(), CustomData.of(forged)));
		flags(false, false);
		assertTrue(TrimResolver.hidden(drawn(), TrimResolver.PREVIEW));
	}

	@Test
	void aHiddenDrawingDoesNotShowItsName() {
		TrimDesign design = new TrimDesign(Optional.of("Rude"), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty());
		TrimsGaloreTrim trim = new TrimsGaloreTrim(new PatternSource.Design(design), new PaletteSource.Ref(TrimsGalore.id("any")), Optional.empty());
		assertTrue(tooltip(trim).contains("Rude"));
		flags(false, true);
		assertFalse(tooltip(trim).contains("Rude"));
		flags(true, false);
		assertFalse(tooltip(trim).contains("Rude"));
	}

	private static String tooltip(TrimsGaloreTrim trim) {
		StringBuilder out = new StringBuilder();
		trim.addToTooltip(Item.TooltipContext.of(HolderLookup.Provider.create(java.util.stream.Stream.of())), line -> out.append(line.getString()), TooltipFlag.NORMAL, new ItemStack(Items.IRON_CHESTPLATE));
		return out.toString();
	}
}
