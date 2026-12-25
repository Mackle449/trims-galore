package io.github.mackle449.trimsgalore.client;

import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The armor stand the GUI 3D previews draw (Dust Tuner, Trimming Station): a client-only entity, never added to the
 * level, dressed with preview pieces and drawn as vanilla's smithing screen draws its stand. One per screen.
 */
public final class PreviewStand {
	/** The preview stand's id: client-only, never in the level (negative ids are never assigned by the server). */
	public static final int ENTITY_ID = -0x7475;
	/** The armor slots, in the order {@link #wearing} takes its pieces. */
	public static final EquipmentSlot[] PIECES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	// Vanilla's standing poses (private on 1.21.1).
	private static final Rotations DEFAULT_LEFT_ARM_POSE = new Rotations(-10.0f, 0.0f, -10.0f);
	private static final Rotations DEFAULT_RIGHT_ARM_POSE = new Rotations(-15.0f, 0.0f, 10.0f);
	private static final Rotations DEFAULT_LEFT_LEG_POSE = new Rotations(-1.0f, 0.0f, -1.0f);
	private static final Rotations DEFAULT_RIGHT_LEG_POSE = new Rotations(1.0f, 0.0f, 1.0f);

	private ArmorStand stand;

	/** An armor piece wearing {@code trim} (sanitized), for a preview only. */
	public static ItemStack trimmed(Item item, TrimsGaloreTrim trim) {
		ItemStack stack = new ItemStack(item);
		stack.set(TrimsGaloreComponents.TRIM.get(), trim.sanitized());
		TrimResolver.markPreview(stack);
		return stack;
	}

	/** The stand wearing {@code pieces} (helmet, chestplate, leggings, boots; an empty stack leaves the slot bare). */
	public ArmorStand wearing(ItemStack... pieces) {
		Minecraft minecraft = Minecraft.getInstance();
		if (stand == null || stand.level() != minecraft.level) {
			stand = new ArmorStand(minecraft.level, 0, 0, 0);
			stand.setId(ENTITY_ID); // never added to the level, but its renderer reads the id
		}
		for (int i = 0; i < PIECES.length; i++) {
			stand.setItemSlot(PIECES[i], i < pieces.length ? pieces[i] : ItemStack.EMPTY);
		}
		return stand;
	}

	/** Shows or hides the stand's own arms (vanilla stands hide them). Call {@link #wearing} first. */
	public void showArms(boolean show) {
		stand.setShowArms(show);
	}

	/**
	 * Poses the limbs: each default standing pose with degrees added to its x rotation, {@code legX} / {@code armX} on
	 * the right leg / arm and their negatives on the left (0, 0 = standing). The stand carries these poses,
	 * so everything posed from it (the drawn stand, the hover outlines) moves together. Call {@link #wearing} first.
	 */
	public void limbs(float legX, float armX) {
		stand.setRightLegPose(swung(DEFAULT_RIGHT_LEG_POSE, legX));
		stand.setLeftLegPose(swung(DEFAULT_LEFT_LEG_POSE, -legX));
		stand.setRightArmPose(swung(DEFAULT_RIGHT_ARM_POSE, armX));
		stand.setLeftArmPose(swung(DEFAULT_LEFT_ARM_POSE, -armX));
	}

	private static Rotations swung(Rotations base, float x) {
		return new Rotations(base.getX() + x, base.getY(), base.getZ());
	}

	/** The stand, facing the viewer (body and head straight), for {@link #draw}. Call {@link #wearing} first. */
	public ArmorStand facingViewer() {
		stand.yBodyRot = stand.yBodyRotO = 180.0f;
		stand.yHeadRot = stand.yHeadRotO = 180.0f;
		stand.setYRot(0.0f); // the base plate turns against this
		stand.yRotO = 0.0f;
		stand.setXRot(0.0f);
		return stand;
	}

	/**
	 * Draws {@code stand} in the GUI box, clipped to it: {@code size} GUI pixels per block, posed as vanilla's GUI entity
	 * renderer does ({@code translation}, then {@code rotation}, both in its y-down space).
	 */
	public static void draw(GuiGraphics g, ArmorStand stand, float size, Vector3fc translation, Quaternionfc rotation,
		int x0, int y0, int x1, int y1) {
		g.enableScissor(x0, y0, x1, y1);
		GuiLayers.above(g); // a zoomed stand reaches behind the panel's depth
		InventoryScreen.renderEntityInInventory(g, (x0 + x1) / 2.0f, (y0 + y1) / 2.0f, size, new Vector3f(translation),
			new Quaternionf(rotation), null, stand);
		GuiLayers.above(g); // and in front of what is drawn over it
		g.disableScissor();
	}
}
