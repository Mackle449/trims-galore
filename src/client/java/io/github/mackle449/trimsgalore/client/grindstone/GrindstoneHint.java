package io.github.mackle449.trimsgalore.client.grindstone;

import io.github.mackle449.trimsgalore.grindstone.Grinding;
import io.github.mackle449.trimsgalore.grindstone.ShardRules;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Warns on the grindstone screen what grinding a lone trimmed piece costs: the shards it gives (the server's
 * {@link ShardRules}, synced on join and reload), a lost custom design, removed enchantments. Drawn after the screen extracts its render state (no mixin); the
 * lines sit in the free area right of the input slots, above the inventory. Looks only: no packets, no state.
 */
public final class GrindstoneHint {
	private static final int DARK_GRAY = 0xFF404040;
	private static final int RED = 0xFFA00000;
	/** Vanilla's grindstone panel is 176x166; the free strip right of the inputs starts here (panel-relative). */
	private static final int PANEL_W = 176;
	private static final int PANEL_H = 166;
	private static final int X = 62;
	private static final int Y = 57;
	private static final int WIDTH = 108;

	private GrindstoneHint() {
	}

	/** A hint line and its text color. */
	public record Line(Component text, int color) {
	}

	/** The lines for these two grindstone inputs; empty unless a lone trimmed piece is in. */
	public static List<Line> lines(ItemStack first, ItemStack second) {
		ItemStack piece = Grinding.strippedPiece(first, second);
		List<Line> lines = new ArrayList<>();
		if (piece.isEmpty()) {
			return lines;
		}
		int shards = ShardRules.synced().amount(piece);
		if (shards > 0) {
			lines.add(new Line(Component.translatable("screen.trimsgalore.grindstone.shards", shards), DARK_GRAY));
		}
		TrimsGaloreTrim ours = piece.get(TrimsGaloreComponents.TRIM);
		if (ours != null && ours.pattern() instanceof PatternSource.Design) {
			lines.add(new Line(Component.translatable("screen.trimsgalore.grindstone.design_lost"), RED));
		}
		if (hasRemovableEnchantment(piece)) {
			lines.add(new Line(Component.translatable("screen.trimsgalore.grindstone.enchantments_removed"), RED));
		}
		return lines;
	}

	/** Vanilla's one-item grind keeps curses, so only a non-curse enchantment gets removed. */
	private static boolean hasRemovableEnchantment(ItemStack piece) {
		return piece.getEnchantments().entrySet().stream().anyMatch(e -> !e.getKey().is(EnchantmentTags.CURSE));
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof GrindstoneScreen grindstone) {
				ScreenEvents.afterExtract(screen).register((s, g, mouseX, mouseY, delta) -> {
					GrindstoneMenu menu = grindstone.getMenu();
					List<Line> lines = lines(menu.getSlot(0).getItem(), menu.getSlot(1).getItem());
					int left = (s.width - PANEL_W) / 2 + X;
					int top = (s.height - PANEL_H) / 2 + Y;
					var font = Minecraft.getInstance().font;
					for (int i = 0; i < lines.size(); i++) {
						Line line = lines.get(i);
						float scale = Math.min(1f, WIDTH / (float) font.width(line.text()));
						g.pose().pushMatrix();
						g.pose().translate(left, top + i * 9);
						g.pose().scale(scale, scale);
						g.text(font, line.text(), 0, 0, line.color(), false);
						g.pose().popMatrix();
					}
				});
			}
		});
	}
}
