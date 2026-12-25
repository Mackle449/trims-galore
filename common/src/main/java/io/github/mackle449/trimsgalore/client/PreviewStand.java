package io.github.mackle449.trimsgalore.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.mackle449.trimsgalore.trim.TrimResolver;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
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

	// Vanilla's standing poses (private on 1.20.1).
	private static final Rotations DEFAULT_LEFT_ARM_POSE = new Rotations(-10.0f, 0.0f, -10.0f);
	private static final Rotations DEFAULT_RIGHT_ARM_POSE = new Rotations(-15.0f, 0.0f, 10.0f);
	private static final Rotations DEFAULT_LEFT_LEG_POSE = new Rotations(-1.0f, 0.0f, -1.0f);
	private static final Rotations DEFAULT_RIGHT_LEG_POSE = new Rotations(1.0f, 0.0f, 1.0f);

	private ArmorStand stand;

	/** An armor piece wearing {@code trim} (sanitized), for a preview only. */
	public static ItemStack trimmed(Item item, TrimsGaloreTrim trim) {
		ItemStack stack = new ItemStack(item);
		TrimsGaloreComponents.TRIM.set(stack, trim.sanitized());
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
		render(g, stand, (x0 + x1) / 2.0f, (y0 + y1) / 2.0f, size, translation, rotation);
		GuiLayers.above(g); // and in front of what is drawn over it
		g.disableScissor();
	}

	/**
	 * 1.20.1's {@code InventoryScreen.renderEntityInInventory} takes whole pixels and no offset, so its steps are repeated
	 * here with both. The scale goes through {@code mulPoseMatrix} as vanilla's does: it leaves the normals alone, which
	 * vanilla's 1.20.1 inventory lights expect.
	 */
	private static void render(GuiGraphics g, ArmorStand stand, float x, float y, float size, Vector3fc translation,
		Quaternionfc rotation) {
		g.pose().pushPose();
		g.pose().translate(x, y, 50.0f);
		g.pose().mulPoseMatrix(new Matrix4f().scaling(size, size, -size));
		g.pose().translate(translation.x(), translation.y(), translation.z());
		g.pose().mulPose(new Quaternionf(rotation));
		Lighting.setupForEntityInInventory();
		EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		RenderSystem.runAsFancy(() -> dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, 1.0f, g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT));
		g.flush();
		dispatcher.setRenderShadow(true);
		g.pose().popPose();
		Lighting.setupFor3DItems();
	}
}
