package io.github.mackle449.trimsgalore.client.station;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.mackle449.trimsgalore.client.PreviewStand;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.armorstand.ArmorStandArmorModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The trimming station's 3D view: the preview armor stand in an orbit view (drag = yaw/pitch, wheel = zoom), framed on
 * the selected piece, with the texel under the net's hover cell outlined on every face that shows it.
 *
 * <p>The view poses the stand exactly as vanilla's GUI entity renderer does (orthographic, {@code size} GUI pixels per
 * block, y down) so the outlines, computed from the same armor stand armor models posed by the same render state, land
 * on the drawn texels. Space names: "entity" = after the living-entity transform (feet at the origin, y up, blocks);
 * the view rotates entity space about {@link #focus}, the framed piece's center.
 *
 * <p>Walk (user, 2026-12-02): the stand's limbs follow {@link WalkCycle} from smooth time. The poses go on the stand,
 * so one render state per frame poses both the drawn stand and the armor models the outlines are computed from.
 */
final class StationViewer {
	static final float DEFAULT_YAW = 30.0f;
	static final float DEFAULT_PITCH = 15.0f;
	static final float MAX_PITCH = 80.0f;
	static final float MIN_ZOOM = 0.35f;
	static final float MAX_ZOOM = 4.0f;
	/** Degrees per GUI pixel of drag. */
	private static final float DRAG_SPEED = 0.8f;
	/** Zoom factor per wheel notch. */
	private static final float WHEEL_STEP = 1.15f;
	/** Share of the view the framed piece fills. */
	private static final float FILL = 0.85f;
	/** Boots: the lower share of the leg boxes framed (the rest of the leg is bare). */
	private static final float BOOTS_SHARE = 0.45f;
	/** The hover outline: the net's hover-cell color, thickness in GUI pixels. */
	private static final int OUTLINE = 0xFFFFFFFF;
	private static final float OUTLINE_WIDTH = 1.0f;
	/** The entity renderer's model offset ({@code LivingEntityRenderer}: models hang 1.501 blocks above the feet). */
	private static final float MODEL_Y = -1.501f;

	private final PreviewStand stand = new PreviewStand();
	private ArmorModelSet<ArmorStandArmorModel> models;
	private Object dressedFor;

	private float yaw = DEFAULT_YAW;
	private float pitch = DEFAULT_PITCH;
	private float zoom = 1.0f;
	/** The piece the framing was computed for (null = reframe at the next draw). */
	private EquipmentSlot framed;
	private int framedW;
	private int framedH;
	private final Vector3f focus = new Vector3f();
	private float baseSize = 40.0f;
	private boolean walking;

	/** Back to the default view of the selected piece. */
	void reset() {
		yaw = DEFAULT_YAW;
		pitch = DEFAULT_PITCH;
		zoom = 1.0f;
		framed = null;
	}

	boolean walking() {
		return walking;
	}

	void setWalking(boolean walking) {
		this.walking = walking;
	}

	void drag(double dx, double dy) {
		yaw += (float) dx * DRAG_SPEED;
		yaw = ((yaw % 360.0f) + 540.0f) % 360.0f - 180.0f;
		pitch = Math.clamp(pitch + (float) dy * DRAG_SPEED, -MAX_PITCH, MAX_PITCH);
	}

	void scroll(double notches) {
		zoom = Math.clamp(zoom * (float) Math.pow(WHEEL_STEP, notches), MIN_ZOOM, MAX_ZOOM);
	}

	/**
	 * Dresses the stand (helmet, chestplate, leggings, boots) when {@code key} changes; the pieces are built only then,
	 * so an unchanged design costs nothing per frame.
	 */
	void dress(Object key, Supplier<ItemStack[]> pieces) {
		Object full = List.of(key, Objects.requireNonNullElse(Minecraft.getInstance().level, "none"));
		if (!full.equals(dressedFor)) {
			stand.wearing(pieces.get());
			stand.showArms(true); // the chest view shows the stand's arms swinging inside the sleeves
			dressedFor = full;
		}
	}

	private ArmorModelSet<ArmorStandArmorModel> models() {
		if (models == null) {
			models = ArmorModelSet.bake(ModelLayers.ARMOR_STAND_ARMOR, Minecraft.getInstance().getEntityModels(), ArmorStandArmorModel::new);
		}
		return models;
	}

	/** The view rotation in the GUI entity renderer's space: its y-down flip, then pitch, then yaw about entity up. */
	private Quaternionf rotation(float yawDeg, float pitchDeg) {
		return new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-pitchDeg)).rotateY((float) Math.toRadians(yawDeg));
	}

	/** Applies the living-entity transform for a stand facing the viewer (body rotation 180 = none). */
	private static void entityTransform(PoseStack pose) {
		pose.scale(-1.0f, -1.0f, 1.0f);
		pose.translate(0.0f, MODEL_Y, 0.0f);
	}

	/**
	 * Draws the stand in the box and, if {@code hoverCell} ({layer, x, y}) is set, outlines that texel on every
	 * front-facing face that samples it. Walking, the limbs take the walk cycle at {@code partialTick}'s smooth time.
	 * Call {@link #dress} first.
	 */
	void draw(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, EquipmentSlot piece, int[] hoverCell, float partialTick) {
		ArmorModelSet<ArmorStandArmorModel> set = models();
		if (framed != piece || framedW != x1 - x0 || framedH != y1 - y0) {
			stand.limbs(0.0f, 0.0f); // frame the standing pose, whatever the walk's phase
			pose(set, stand.renderState());
			frame(set.get(piece), piece, x1 - x0, y1 - y0);
			framed = piece;
			framedW = x1 - x0;
			framedH = y1 - y0;
		}
		if (walking) {
			Level level = Minecraft.getInstance().level;
			float t = WalkCycle.seconds(level == null ? 0L : level.getGameTime(), partialTick);
			stand.limbs(WalkCycle.leg(t), WalkCycle.arm(t));
		} else {
			stand.limbs(0.0f, 0.0f);
		}
		ArmorStandRenderState state = stand.renderState();
		pose(set, state); // the outlines below use these same per-part poses
		Quaternionf rotation = rotation(yaw, pitch);
		Vector3f translation = rotation.transform(new Vector3f(focus)).negate();
		float size = baseSize * zoom;
		PreviewStand.draw(g, state, size, translation, rotation, x0, y0, x1, y1);
		if (hoverCell != null) {
			outline(g, state, x0, y0, x1, y1, size, translation, rotation, hoverCell);
		}
	}

	/** Poses the armor models exactly as the stand's render will: the renderer runs the same setupAnim on its state. */
	private static void pose(ArmorModelSet<ArmorStandArmorModel> set, ArmorStandRenderState state) {
		for (EquipmentSlot slot : PreviewStand.PIECES) {
			ArmorStandArmorModel model = set.get(slot);
			model.resetPose();
			model.setupAnim(state);
		}
	}

	/** Centers the view on the piece's model and sizes it so the piece fills the box at the default angles. */
	private void frame(ArmorStandArmorModel model, EquipmentSlot piece, int w, int h) {
		PoseStack pose = new PoseStack();
		entityTransform(pose);
		Vector3f min = new Vector3f(Float.MAX_VALUE);
		Vector3f max = new Vector3f(-Float.MAX_VALUE);
		model.root().getExtentsForGui(pose, p -> {
			min.min(p);
			max.max(p);
		});
		if (min.x > max.x) {
			focus.set(0.0f, 1.0f, 0.0f);
			baseSize = h * FILL / 2.0f;
			return;
		}
		if (piece == EquipmentSlot.FEET) {
			max.y = min.y + (max.y - min.y) * BOOTS_SHARE;
		}
		focus.set(min).add(max).mul(0.5f);
		Quaternionf rotation = rotation(DEFAULT_YAW, DEFAULT_PITCH);
		float ex = 0.0f;
		float ey = 0.0f;
		for (int i = 0; i < 8; i++) {
			Vector3f c = new Vector3f((i & 1) == 0 ? min.x : max.x, (i & 2) == 0 ? min.y : max.y, (i & 4) == 0 ? min.z : max.z).sub(focus);
			rotation.transform(c);
			ex = Math.max(ex, Math.abs(c.x));
			ey = Math.max(ey, Math.abs(c.y));
		}
		baseSize = Math.min(w * FILL / (2.0f * Math.max(ex, 1.0e-3f)), h * FILL / (2.0f * Math.max(ey, 1.0e-3f)));
	}

	/**
	 * The hover outline: the texel's corners on each face of the worn pieces' models that samples it (design layer 1 =
	 * helmet, chestplate, boots; layer 2 = leggings), projected as the stand is drawn; faces turned away are skipped.
	 */
	private void outline(GuiGraphicsExtractor g, ArmorStandRenderState state, int x0, int y0, int x1, int y1, float size,
		Vector3f translation, Quaternionf rotation, int[] cell) {
		g.enableScissor(x0, y0, x1, y1);
		for (EquipmentSlot slot : PreviewStand.PIECES) {
			boolean leggings = slot == EquipmentSlot.LEGS;
			if (leggings != (cell[0] == 2) || worn(state, slot).isEmpty()) {
				continue;
			}
			PoseStack pose = new PoseStack();
			// GUI entity renderer: box center, size per block (z flipped), its translation and rotation, then the entity.
			pose.translate((x0 + x1) / 2.0f, (y0 + y1) / 2.0f, 0.0f);
			pose.scale(size, size, -size);
			pose.translate(translation.x, translation.y, translation.z);
			pose.rotate(rotation);
			entityTransform(pose);
			for (TexelFaces.Hit hit : TexelFaces.find(models().get(slot).root(), pose, 64, 32, cell[1], cell[2])) {
				if (hit.normal().z() <= 0.0f) {
					continue; // facing away from the viewer
				}
				Vector3f[] c = hit.corners();
				for (int i = 0; i < 4; i++) {
					line(g, c[i].x, c[i].y, c[(i + 1) % 4].x, c[(i + 1) % 4].y);
				}
			}
		}
		g.disableScissor();
	}

	private static ItemStack worn(ArmorStandRenderState state, EquipmentSlot slot) {
		return switch (slot) {
			case HEAD -> state.headEquipment;
			case CHEST -> state.chestEquipment;
			case LEGS -> state.legsEquipment;
			default -> state.feetEquipment;
		};
	}

	/** A line {@link #OUTLINE_WIDTH} thick from (ax, ay) to (bx, by), extended at both ends so corners close. */
	private static void line(GuiGraphicsExtractor g, float ax, float ay, float bx, float by) {
		float len = (float) Math.hypot(bx - ax, by - ay);
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(ax, ay);
		pose.rotate((float) Math.atan2(by - ay, bx - ax));
		pose.translate(-OUTLINE_WIDTH / 2.0f, -OUTLINE_WIDTH / 2.0f);
		pose.scale(len + OUTLINE_WIDTH, OUTLINE_WIDTH);
		g.fill(0, 0, 1, 1, OUTLINE);
		pose.popMatrix();
	}
}
