package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.ShareCode;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Dust and design share codes on the clipboard (the Copy and Paste buttons). The clipboard is never logged. */
public final class DustCodes {
	/** A pasted dust ready to use (empty = nothing to use) and the one line to show (empty = all of it came over). */
	public record Pasted(Optional<JournalEntry> entry, Optional<Component> note) {
	}

	private DustCodes() {
	}

	/** Puts {@code entry}'s code on the clipboard; returns the line to show. */
	public static Component copy(JournalEntry entry, TrimPalette shown) {
		Minecraft.getInstance().keyboardHandler.setClipboard(ShareCode.encode(entry, shown));
		return line("copied");
	}

	/** The dust in the clipboard's text, adapted to this game. */
	public static Pasted paste() {
		Minecraft minecraft = Minecraft.getInstance();
		ShareCode.Read read = ShareCode.read(minecraft.keyboardHandler.getClipboard());
		if (read instanceof ShareCode.Read.Ok ok) {
			ShareCode.Adapted dust = Journal.adapt(minecraft.level.registryAccess(), ok);
			String missing = dust.unknownMaterial() ? dust.unknownStyle() ? "unknown_both" : "unknown_material"
				: dust.unknownStyle() ? "unknown_style" : null;
			return new Pasted(Optional.of(dust.entry()), Optional.ofNullable(missing).map(DustCodes::line));
		}
		return new Pasted(Optional.empty(), Optional.of(line(((ShareCode.Read.Failure) read).name().toLowerCase(java.util.Locale.ROOT))));
	}

	/** A pasted design, or (when empty) the line to show. */
	public record PastedDesign(Optional<TrimDesign> design, Optional<Component> note) {
	}

	/** Puts {@code design}'s code on the clipboard; returns the line to show. */
	public static Component copy(TrimDesign design) {
		Minecraft.getInstance().keyboardHandler.setClipboard(design.toShareCode());
		return line("copied");
	}

	public static PastedDesign pasteDesign() {
		TrimDesign.SharedDesign read = TrimDesign.fromShareCode(Minecraft.getInstance().keyboardHandler.getClipboard());
		if (read instanceof TrimDesign.SharedDesign.Ok ok) {
			return new PastedDesign(Optional.of(ok.design()), Optional.empty());
		}
		return new PastedDesign(Optional.empty(), Optional.of(line(switch ((TrimDesign.SharedDesign.Failure) read) {
			case NO_CODE -> "no_design_code";
			case BAD -> "bad_design";
			case NEWER -> "newer";
		})));
	}

	/** The line {@code screen.trimsgalore.share.<key>}. */
	public static Component line(String key) {
		return Component.translatable("screen.trimsgalore.share." + key);
	}
}
