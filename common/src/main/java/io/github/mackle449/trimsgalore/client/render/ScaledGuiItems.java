package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * Enlarged GUI item icons. 1.21.1 draws GUI items at screen resolution, so a scaled pose is enough (26.3 needs its own
 * picture-in-picture renderer for this).
 */
public final class ScaledGuiItems {
	/** The depth vanilla draws a GUI item's center at. */
	private static final float ITEM_Z = 150.0f;

	private ScaledGuiItems() {
	}

	/** One icon: {@code stack} drawn {@code scale} x 16 GUI px square with its top left at ({@code x}, {@code y}). */
	public record Icon(ItemStack stack, int x, int y, int scale) {
	}

	/** Draws {@code icons} at GUI coordinates (under the current pose, which the screens leave at identity). */
	public static void draw(GuiGraphics g, List<Icon> icons) {
		PoseStack pose = g.pose();
		for (Icon icon : icons) {
			pose.pushPose();
			// Scaled in depth too, as vanilla's item transform is; the shift keeps the center at vanilla's depth, under tooltips.
			pose.translate(icon.x(), icon.y(), ITEM_Z * (1 - icon.scale()));
			pose.scale(icon.scale(), icon.scale(), icon.scale());
			g.renderItem(icon.stack(), 0, 0);
			pose.popPose();
		}
	}
}
