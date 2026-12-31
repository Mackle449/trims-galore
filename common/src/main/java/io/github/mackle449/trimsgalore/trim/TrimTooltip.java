package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.ShareCode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.TooltipFlag;

/** The lines dust, trimmed armor and written templates share: short by default, details on Shift. */
public final class TrimTooltip {
	public static final String HOLD_SHIFT_KEY = "item.trimsgalore.tooltip.hold_shift";
	public static final String CODE_KEY = "item.trimsgalore.tooltip.code";
	public static final String CODES_KEY = "item.trimsgalore.tooltip.codes";
	public static final String COPY_KEY = "item.trimsgalore.tooltip.copy";
	public static final String COPY_BOTH_KEY = "item.trimsgalore.tooltip.copy_both";
	private static final String COPIED_KEY = "screen.trimsgalore.share.copied";
	private static final String NAME_KEY = "screen.trimsgalore.share.name";

	public static volatile TooltipView view = new TooltipView() {
	};

	/** What an item can share; nothing is encoded until {@link #codes()}, so asking is cheap. */
	public record Share(Optional<TrimDesign> design, Optional<JournalEntry> dust, Optional<TrimPalette> shown) {
		static final Share NONE = new Share(Optional.empty(), Optional.empty(), Optional.empty());

		public boolean isEmpty() {
			return design.isEmpty() && dust.isEmpty();
		}

		/** The design code, then the dust code. The last answer is kept: tooltips are rebuilt every frame. */
		public List<String> codes() {
			synchronized (TrimTooltip.class) {
				if (!equals(lastShare)) {
					List<String> codes = new ArrayList<>(2);
					design.ifPresent(d -> codes.add(d.toShareCode()));
					dust.ifPresent(d -> codes.add(ShareCode.encode(d, shown.orElseThrow())));
					lastCodes = List.copyOf(codes);
					lastShare = this;
				}
				return lastCodes;
			}
		}
	}

	private static Share lastShare;
	private static List<String> lastCodes;

	private TrimTooltip() {
	}

	/** What the item holding {@code components} can share: trimmed armor, a written template or a trimming dust. */
	public static Share share(DataComponentHolder components) {
		TrimsGaloreTrim trim = components.get(TrimsGaloreComponents.TRIM.get());
		if (trim != null) {
			return share(trim, components);
		}
		TrimDesign design = components.get(TrimsGaloreComponents.DESIGN.get());
		if (design != null) {
			return new Share(visible(new PatternSource.Design(design), components), Optional.empty(), Optional.empty());
		}
		return dustShare(JournalEntry.ofDust(components, name()));
	}

	/** Trimmed armor: a drawing's code unless it is hidden, a dust code unless it wears a plain material. */
	static Share share(TrimsGaloreTrim trim, DataComponentHolder components) {
		Optional<JournalEntry> entry = trim.palette() instanceof PaletteSource.Ref
			? Optional.empty() : Optional.of(JournalEntry.of(name(), trim, trim.palette()));
		Share dust = dustShare(entry);
		return new Share(visible(trim.pattern(), components), dust.dust(), dust.shown());
	}

	private static Share dustShare(Optional<JournalEntry> entry) {
		Optional<TrimPalette> shown = entry.flatMap(e -> view.palette(e.palette()));
		return shown.isEmpty() ? Share.NONE : new Share(Optional.empty(), entry, shown);
	}

	private static Optional<TrimDesign> visible(PatternSource pattern, DataComponentHolder components) {
		return pattern instanceof PatternSource.Design d && !TrimResolver.hidden(d, components.get(DataComponents.CUSTOM_DATA))
			? Optional.of(d.design()) : Optional.empty();
	}

	private static String name() {
		return Component.translatable(NAME_KEY).getString();
	}

	/** A trimming dust's lines, whichever of its three components is asked. */
	static void dust(HolderLookup.Provider registries, Consumer<Component> out, TooltipFlag flag,
			DustComposition composition, TunedDust tuned, TrimStyleComponent style) {
		if (composition != null) {
			composition.lines(registries, view.shiftDown()).forEach(out);
		}
		Optional<PaletteSource> palette = composition != null ? Optional.of(new PaletteSource.Blend(composition))
			: Optional.ofNullable(tuned).flatMap(TunedDust::palette).map(PaletteSource.Colors::new);
		Optional<JournalEntry> entry = palette.map(p -> JournalEntry.ofDust(name(), p, style,
			tuned == null ? Optional.empty() : tuned.params()));
		details(out, flag, palette, style == null ? Optional.empty() : style.style(), style != null && style.glow(),
			tuned == null ? Optional.empty() : tuned.params(), dustShare(entry),
			composition != null && composition.weights().size() > DustComposition.MAX_LISTED);
	}

	/** Everything after the materials: swatches, hex, style, settings, code, and the Shift hint. */
	static void details(Consumer<Component> out, TooltipFlag flag, Optional<PaletteSource> palette,
			Optional<net.minecraft.core.Holder<TrimStyle>> style, boolean glow, Optional<StyleParams> params, Share share,
			boolean moreMaterials) {
		boolean shift = view.shiftDown();
		Optional<TrimPalette> shown = palette.flatMap(p -> p instanceof PaletteSource.Colors c
			? Optional.of(c.palette()) : view.palette(p));
		List<Component> settings = style.map(s -> view.settings(s.value().effect(), s.value().params(), params))
			.orElse(List.of());
		if (shift) {
			shown.ifPresent(p -> p.addToTooltip(out, flag));
		}
		styleLine(style, glow).ifPresent(out);
		if (shift) {
			settings.forEach(line -> out.accept(indented(line, ChatFormatting.DARK_GRAY)));
			codeLines(out, share);
		} else if (shown.isPresent() || !settings.isEmpty() || !share.isEmpty() || moreMaterials) {
			hint(out);
		}
	}

	static void hint(Consumer<Component> out) {
		out.accept(Component.translatable(HOLD_SHIFT_KEY).withStyle(ChatFormatting.DARK_GRAY));
	}

	static Optional<Component> styleLine(Optional<net.minecraft.core.Holder<TrimStyle>> style, boolean glow) {
		if (style.isEmpty()) {
			return glow ? Optional.of(TrimStyle.glowLine()) : Optional.empty();
		}
		MutableComponent line = style.get().value().tooltipLine().copy();
		if (glow) {
			line.append(", ").append(Component.translatable(TrimStyle.GLOW_KEY));
		}
		return Optional.of(line);
	}

	static void codeLines(Consumer<Component> out, Share share) {
		if (share.isEmpty()) {
			return;
		}
		List<String> codes = share.codes();
		boolean both = codes.size() > 1;
		Object[] shortened = codes.stream().map(c -> cut(c, both ? 9 : 18)).toArray();
		out.accept(Component.translatable(both ? CODES_KEY : CODE_KEY, shortened).withStyle(ChatFormatting.GRAY));
		String key = view.justCopied(String.join(" ", codes)) ? COPIED_KEY : both ? COPY_BOTH_KEY : COPY_KEY;
		out.accept(indented(Component.translatable(key), ChatFormatting.DARK_GRAY));
	}

	private static String cut(String code, int length) {
		return code.substring(0, Math.min(length, code.length())) + "...";
	}

	static Component indented(Component line, ChatFormatting color) {
		return CommonComponents.space().withStyle(color).append(line);
	}
}
