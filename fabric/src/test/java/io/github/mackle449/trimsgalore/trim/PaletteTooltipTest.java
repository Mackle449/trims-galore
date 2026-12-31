package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.armortrim.TrimMaterials;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PaletteTooltipTest {
	private static final DataComponentHolder NONE = () -> DataComponentMap.EMPTY;

	private static final TrimPalette PALETTE = TrimPalette.of(0xFF102030, 0xFF203040, 0xFF304050, 0xFF405060,
		0xFF506070, 0xFF607080, 0xFF708090, 0xFF8090A0);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@AfterEach
	void restore() {
		TrimTooltip.view = new TooltipView() {
		};
	}

	private static void holdShift() {
		TrimTooltip.view = new TooltipView() {
			@Override
			public boolean shiftDown() {
				return true;
			}
		};
	}

	private static List<Component> lines(TrimsGaloreTrim trim, TooltipFlag flag) {
		List<Component> out = new ArrayList<>();
		Item.TooltipContext context = Item.TooltipContext.of(HolderLookup.Provider.create(java.util.stream.Stream.of()));
		trim.addToTooltip(context, out::add, flag, NONE);
		return out;
	}

	private static List<Integer> swatchColors(Component line) {
		List<Integer> colors = new ArrayList<>();
		for (Component part : line.getSiblings()) {
			assertEquals("\u25A0", part.getString());
			colors.add(part.getStyle().getColor().getValue());
		}
		return colors;
	}

	@Test
	void colorsTrimShowsEightSwatchesInOrderOnShiftOnly() {
		TrimsGaloreTrim trim = new TrimsGaloreTrim(new PatternSource.Design(TrimDesign.of(Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty())),
			new PaletteSource.Colors(PALETTE), Optional.empty(), false);
		List<String> normal = lines(trim, TooltipFlag.ADVANCED).stream().map(Component::getString).toList();
		assertTrue(normal.stream().noneMatch(l -> l.contains("\u25A0") || l.contains("#")), normal.toString());
		assertEquals(TrimTooltip.HOLD_SHIFT_KEY, normal.getLast());
		holdShift();
		List<Component> lines = lines(trim, TooltipFlag.NORMAL);
		Component swatches = lines.stream().filter(l -> l.getSiblings().size() == TrimPalette.SIZE).findFirst().orElseThrow();
		assertEquals(PALETTE.colors().stream().map(c -> c & 0xFFFFFF).toList(), swatchColors(swatches));
		assertTrue(lines.stream().noneMatch(l -> l.getString().contains("#")), "hex codes only with advanced tooltips");
	}

	@Test
	void advancedTooltipsAddTheHexCodesThreePerLine() {
		holdShift();
		TrimsGaloreTrim trim = new TrimsGaloreTrim(new PatternSource.Design(TrimDesign.of(Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty())),
			new PaletteSource.Colors(PALETTE), Optional.empty(), false);
		List<Component> lines = lines(trim, TooltipFlag.ADVANCED);
		List<String> text = lines.stream().map(l -> l.getString().trim()).toList();
		assertTrue(text.contains("#102030 #203040 #304050"), text.toString());
		assertTrue(text.contains("#405060 #506070 #607080"), text.toString());
		assertTrue(text.contains("#708090 #8090A0"), text.toString());
	}

	/** REI builds tooltips off the main thread, with no registries. */
	@Test
	void noRegistriesJustDropsTheMaterialNames() {
		DustComposition gold = DustComposition.of(TrimMaterials.GOLD);
		List<Component> out = new ArrayList<>();
		gold.addToTooltip(Item.TooltipContext.EMPTY, out::add, TooltipFlag.NORMAL, NONE);
		assertEquals(0, out.size());
		new TrimsGaloreTrim(new PatternSource.Design(TrimDesign.of(Cells.empty(), Cells.empty())), new PaletteSource.Blend(gold),
			Optional.empty(), false).addToTooltip(Item.TooltipContext.EMPTY, out::add, TooltipFlag.NORMAL, NONE);
		assertEquals(3, out.size(), out.toString()); // the header, the pattern, and Shift for the drawing's code
	}

	@Test
	void tunedDustShowsSwatchesOnShiftAndNoTunedLine() {
		List<Component> out = new ArrayList<>();
		TunedDust dust = new TunedDust(PALETTE, Optional.empty());
		TrimTooltip.dust(Item.TooltipContext.of(HolderLookup.Provider.create(java.util.stream.Stream.of())).registries(),
			out::add, TooltipFlag.NORMAL, null, dust, null);
		assertEquals(List.of(TrimTooltip.HOLD_SHIFT_KEY), out.stream().map(Component::getString).toList());
		holdShift();
		out.clear();
		TrimTooltip.dust(null, out::add, TooltipFlag.NORMAL, null, dust, null);
		assertEquals(1, out.size(), out.toString());
		assertEquals(TextColor.fromRgb(0x102030), out.getFirst().getSiblings().getFirst().getStyle().getColor());
	}
}
