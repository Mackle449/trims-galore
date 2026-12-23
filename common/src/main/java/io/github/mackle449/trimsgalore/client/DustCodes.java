package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.journal.Journal;
import io.github.mackle449.trimsgalore.journal.JournalEntry;
import io.github.mackle449.trimsgalore.journal.ShareCode;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Dust share codes on the clipboard (the Dust Tuner's and the journal's Copy and Paste). The clipboard is never logged. */
public final class DustCodes {
	/**
	 * A pasted dust ready to use, with the sharer's colors (empty = nothing to use), and the one line to show (empty = all
	 * of it came over).
	 */
	public record Pasted(Optional<ShareCode.Read.Ok> dust, Optional<Component> note) {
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
			return new Pasted(Optional.of(new ShareCode.Read.Ok(dust.entry(), ok.colors())), Optional.ofNullable(missing).map(DustCodes::line));
		}
		return new Pasted(Optional.empty(), Optional.of(line(((ShareCode.Read.Failure) read).name().toLowerCase(java.util.Locale.ROOT))));
	}

	/** The line {@code screen.trimsgalore.share.<key>}. */
	public static Component line(String key) {
		return Component.translatable("screen.trimsgalore.share." + key);
	}
}
