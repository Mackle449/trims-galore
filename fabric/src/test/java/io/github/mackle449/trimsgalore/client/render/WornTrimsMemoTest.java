package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The worn renderer's per-tick memo ({@link WornTrims#read}), with any object as the wearer. */
class WornTrimsMemoTest {
	private final Object wearer = new Object();

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void view() {
		RegistryView.serverStopped();
		RegistryAccess none = new RegistryAccess.ImmutableRegistryAccess(List.of());
		RegistryView.client(() -> none);
		WornTrims.forget();
	}

	@AfterEach
	void reset() {
		TrimResolver.setShowDrawnTrims(true);
		RegistryView.serverStopped();
		RegistryView.client(() -> null);
		WornTrims.forget();
	}

	/** A drawn design with tuned colors: a trim that needs no registry entry. */
	private static ItemStack drawn(String name) {
		ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
		TrimsGaloreComponents.TRIM.set(stack, new TrimsGaloreTrim(
			new PatternSource.Design(new TrimDesign(Optional.of(name), Cells.empty().with(10, 10, Cells.DRAWN), Cells.empty())),
			new PaletteSource.Colors(TrimPalette.of(1, 2, 3, 4, 5, 6, 7, 8)), Optional.empty(), false));
		return stack;
	}

	private WornTrims.Read read(ItemStack stack) {
		return WornTrims.read(wearer, EquipmentSlot.CHEST, stack);
	}

	private static String name(WornTrims.Read read) {
		return ((PatternSource.Design) read.trim().pattern()).design().name().orElseThrow();
	}

	private static void rename(ItemStack stack, String name) {
		stack.getTag().getCompound(TrimsGaloreComponents.TRIM.key()).getCompound("pattern").getCompound("design")
			.putString("name", name);
	}

	@Test
	void aReadIsReusedInATickAndMadeAgainInTheNext() {
		ItemStack stack = drawn("one");
		WornTrims.Read first = read(stack);
		assertSame(first, read(stack));
		rename(stack, "two"); // in place: the same tag instance
		assertSame(first, read(stack), "the same tick");
		WornTrims.tick();
		assertNotSame(first, read(stack));
		assertTrue(name(read(stack)).equals("two"), name(read(stack)));
	}

	@Test
	void anotherTagInstanceIsReadAtOnce() {
		assertTrue(name(read(drawn("one"))).equals("one"));
		assertTrue(name(read(drawn("two"))).equals("two"));
	}

	@Test
	void slotsAndWearersKeepTheirOwn() {
		ItemStack one = drawn("one");
		WornTrims.Read chest = read(one);
		WornTrims.read(wearer, EquipmentSlot.FEET, drawn("boots"));
		WornTrims.read(new Object(), EquipmentSlot.CHEST, drawn("other"));
		assertSame(chest, read(one));
	}

	@Test
	void aStackWithoutOurTrimIsVanillas() {
		WornTrims.Read plain = read(new ItemStack(Items.IRON_CHESTPLATE));
		assertNull(plain.trim());
		assertFalse(plain.hidden());
		ItemStack bad = new ItemStack(Items.IRON_CHESTPLATE);
		bad.getOrCreateTag().putString(TrimsGaloreComponents.TRIM.key(), "junk");
		assertNull(read(bad).trim(), "unreadable");
		assertFalse(read(bad).hidden());
	}

	@Test
	void aDrawnTrimSwitchedOffIsHiddenAndComesBack() {
		ItemStack stack = drawn("one");
		assertNotNull(read(stack).trim());
		TrimResolver.setShowDrawnTrims(false);
		WornTrims.tick();
		assertNull(read(stack).trim());
		assertTrue(read(stack).hidden());
		TrimResolver.setShowDrawnTrims(true);
		WornTrims.tick();
		assertNotNull(read(stack).trim());
		assertFalse(read(stack).hidden());
	}
}
