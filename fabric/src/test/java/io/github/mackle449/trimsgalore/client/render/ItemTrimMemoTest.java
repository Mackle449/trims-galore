package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.RegistryView;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The item icons' per-tick memo ({@link ItemTrimLayers#read}). */
class ItemTrimMemoTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		RegistryView.serverStopped();
		RegistryAccess none = new RegistryAccess.ImmutableRegistryAccess(List.of());
		RegistryView.client(() -> none);
	}

	@AfterEach
	void reset() {
		TrimResolver.setShowDrawnTrims(true);
	}

	@Test
	void aReadIsReusedInATickAndSeesTheDrawnSwitchInTheNext() {
		ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(stack, new TrimsGaloreTrim(
			new PatternSource.Design(new TrimDesign(Optional.of("memo"), Cells.empty().with(10, 10, Cells.DRAWN), Cells.empty())),
			new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), Optional.empty(), false));
		ItemTrimLayers.Read first = ItemTrimLayers.read(stack);
		assertTrue(first.source().isPresent());
		assertSame(first, ItemTrimLayers.read(stack));
		TrimResolver.setShowDrawnTrims(false);
		assertSame(first, ItemTrimLayers.read(stack), "the same tick");
		WornTrims.tick();
		ItemTrimLayers.Read off = ItemTrimLayers.read(stack);
		assertNotSame(first, off);
		assertTrue(off.hidden());
		assertTrue(off.source().isEmpty(), "a hidden trim draws no layer");
	}
}
