package io.github.mackle449.trimsgalore.client.render.voided;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.mackle449.trimsgalore.client.config.TrimsGaloreClientConfig;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.render.LruCache;
import io.github.mackle449.trimsgalore.client.render.StyleSettings;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws Voided trims: the trim's opaque texels as a {@link TrimTexelMesh} with {@link VoidedPipeline}'s render type,
 * in place of the trim layer. Worn armor walks the armor model's visible parts (already posed); item icons, held,
 * dropped and framed items and the dust icon draw the item slab mesh from the item renderer. Meshes are cached per base
 * texture (worn: per cube of the model too; cubes are stable within a baked model), bounded, and cleared on resource
 * reload; a drawn design's generated base is just another base texture. Under a shader pack, world draws take the
 * projected route instead ({@link VoidedRoute}); if that can't draw (or Iris's API can't be asked), the caller draws the
 * ordinary trim. Render thread only.
 */
public final class VoidedRenderer {
	/** Base textures with cached meshes (vanilla patterns x 2 layers fit; designs come and go). */
	private static final int MAX_BASE_TEXTURES = 96;
	/** Generated items are 1/16 block thick, centered: the layer slab spans z 7.5/16 to 8.5/16. */
	private static final float ITEM_Z_BACK = 7.5f / 16, ITEM_Z_FRONT = 8.5f / 16;

	private static final LruCache<ResourceLocation, Map<ModelPart.Cube, float[]>> WORN_MESHES = new LruCache<>(MAX_BASE_TEXTURES, m -> { });
	private static final LruCache<ResourceLocation, float[]> ITEM_MESHES = new LruCache<>(MAX_BASE_TEXTURES, m -> { });

	/** Computed colors, shared by every piece and frame that asks for the same look. */
	private static final VoidedColorMemo COLORS = new VoidedColorMemo();

	private VoidedRenderer() {
	}

	/**
	 * True if the style is Voided (the end_portal effect) and draws as such: false while the voidedEffect option is off, so
	 * every caller draws the ordinary trim in its palette.
	 */
	public static boolean isVoided(Optional<Holder<TrimStyle>> style) {
		return style.isPresent() && style.get().value().effect() instanceof StyleEffect.EndPortal && TrimsGaloreClientConfig.options().voidedEffect();
	}

	/**
	 * The settings to draw with (brightness, nearest and farthest layer shades): the style's effect, then the trim's own
	 * params ({@link StyleSettings}); the defaults if it is not Voided.
	 */
	public static StyleEffect.EndPortal settings(Optional<Holder<TrimStyle>> style, Optional<StyleParams> params) {
		return StyleSettings.effect(style, params).orElse(null) instanceof StyleEffect.EndPortal e
			? e : new StyleEffect.EndPortal();
	}

	/**
	 * The 16 layer colors for a palette and settings; empty if the shader can't
	 * be built.
	 */
	public static Optional<float[]> colors(TrimPalette palette, StyleEffect.EndPortal settings) {
		return colors(palette, settings, settings.anchor() == StyleEffect.EndPortal.Anchor.ARMOR);
	}

	/** As {@link #colors(TrimPalette, StyleEffect.EndPortal)}; {@code uvAnchor}: the shader reads the mesh's UV for the stars. */
	private static Optional<float[]> colors(TrimPalette palette, StyleEffect.EndPortal settings, boolean uvAnchor) {
		if (IrisCompat.unreachable() || !VoidedPipeline.ensureCompiled()) {
			return Optional.empty();
		}
		return VoidedPipeline.vanillaColors().map(vanilla -> COLORS.get(palette, vanilla, settings, uvAnchor));
	}

	public static void clearCaches() {
		WORN_MESHES.clear();
		ITEM_MESHES.clear();
		COLORS.clear();
		VoidedProjected.reload();
	}

	/**
	 * Draws the shader pack route's stars for the looks drawn last frame ({@link VoidedStarTargets}); called before the
	 * world is drawn, in which Iris would not run our shader.
	 */
	public static void drawPackStars() {
		VoidedStarTargets.drawPending();
	}

	/** How a draw happening now reaches the screen; {@code gui} = a GUI draw. */
	private static VoidedRoute route(boolean gui) {
		IrisCompat.State iris = IrisCompat.state();
		return VoidedRoute.choose(iris, gui, iris == IrisCompat.State.PACK && IrisCompat.renderingShadowPass());
	}

	/** False only under a shader pack when the world route can't draw: the trim then draws unstyled everywhere. */
	private static boolean routable() {
		return !IrisCompat.shaderPackInUse() || VoidedProjected.available();
	}

	private static Optional<TrimTexelMesh.Mask> mask(ResourceLocation baseTexture) {
		return CustomTrimTextures.cache().trimAlpha(Minecraft.getInstance().getResourceManager(), baseTexture)
			.map(alpha -> TrimTexelMesh.Mask.ofAlpha(alpha.width(), alpha.height(), alpha.alpha()));
	}

	/** True inside a GUI (the world is always perspective). */
	private static boolean orthographic() {
		return RenderSystem.getProjectionMatrix().m23() == 0;
	}

	// ---- worn ------------------------------------------------------------------------------------------------

	/**
	 * Draws a worn Voided trim layer in place of the normal trim. False (nothing drawn) if the shader or the base texture
	 * isn't available, or the model isn't a humanoid one; the caller then draws the ordinary trim. In a GUI entity preview
	 * the mesh draws as {@link VoidedGuiView} describes (1.21.1 draws it straight into the window, in GUI pixels; only
	 * ratios matter there).
	 */
	public static boolean submitWorn(MultiBufferSource buffers, Model model, PoseStack poseStack, TrimPalette palette,
		StyleEffect.EndPortal settings, ResourceLocation baseTexture) {
		if (!(model instanceof HumanoidModel<?> humanoid)) {
			return false;
		}
		boolean armorAnchor = settings.anchor() == StyleEffect.EndPortal.Anchor.ARMOR;
		boolean gui = orthographic();
		// A screen-anchored preview feeds the stars a virtual camera's screen coordinate through the anchor attribute.
		boolean guiScreen = gui && !armorAnchor;
		Optional<float[]> colors = colors(palette, settings, armorAnchor || guiScreen);
		if (colors.isEmpty() || !routable()) {
			return false;
		}
		Map<ModelPart.Cube, float[]> meshes = WORN_MESHES.getOrCreate(baseTexture, id -> new IdentityHashMap<>());
		if (meshes.isEmpty() && mask(baseTexture).isEmpty()) {
			return false;
		}
		// Asked once per piece, not per cube.
		VoidedRoute route = route(gui);
		if (route == VoidedRoute.NONE) {
			return true;
		}
		boolean projected = route == VoidedRoute.PROJECTED;
		// The preview's scale is the entity pose's, before any part.
		GuiView view = gui ? GuiView.of(poseStack.last(), guiScreen) : null;
		// The mesh of every visible cube, posed. 1.21.1's armor models have no root part: walk the parts renderToBuffer
		// draws, a baby's scaled as it scales them.
		Consumer<BiConsumer<PoseStack.Pose, float[]>> pieces = emitter -> {
			ModelPart.Visitor visitor = (pose, path, index, cube) -> emitter.accept(pose, meshes.computeIfAbsent(cube,
				c -> mask(baseTexture).map(m -> TrimTexelMesh.build(faces(c), m, 0f)).orElse(new float[0])));
			walk(poseStack, visitor, humanoid.young, 0.75f, 1f, humanoid.head);
			// The hat is one of a baby's body parts in vanilla.
			walk(poseStack, visitor, humanoid.young, 0.5f, 1.5f, humanoid.body, humanoid.rightArm, humanoid.leftArm,
				humanoid.rightLeg, humanoid.leftLeg, humanoid.hat);
		};
		if (projected) {
			for (VoidedProjected.Underlay under : VoidedProjected.Underlay.values()) {
				VertexConsumer consumer = buffers.getBuffer(VoidedProjected.underlayType(under, VoidedProjected.Draw.WORN));
				pieces.accept((pose, mesh) -> VoidedProjected.emitUnderlay(pose, consumer, mesh, 1f / 16f));
			}
		}
		VertexConsumer consumer = buffers.getBuffer(
			projected ? VoidedProjected.colorType(colors.get(), VoidedProjected.Draw.WORN) : VoidedPipeline.worn(colors.get(), gui));
		pieces.accept((pose, mesh) -> {
			if (projected) {
				VoidedProjected.emit(pose, consumer, mesh, 1f / 16f, 1f / 16f, colors.get());
			} else if (view == null) {
				emit(pose, consumer, mesh, 1f / 16f, armorAnchor ? 1f / 16f : 0f);
			} else {
				emitGui(pose, consumer, mesh, armorAnchor ? 1f / 16f : 0f, view);
			}
		});
		return true;
	}

	/** Visits the visible ones of {@code parts}; for a baby, scaled and moved down as {@code AgeableListModel} draws them. */
	private static void walk(PoseStack stack, ModelPart.Visitor visitor, boolean young, float babyScale, float babyY,
		ModelPart... parts) {
		stack.pushPose();
		if (young) {
			stack.scale(babyScale, babyScale, babyScale);
			stack.translate(0f, babyY, 0f);
		}
		for (ModelPart part : parts) {
			// visit() ignores both flags.
			if (part.visible && !part.skipDraw) {
				part.visit(stack, visitor);
			}
		}
		stack.popPose();
	}

	/** A cube's faces as plain arrays (positions in model pixels, as the polygons store them). */
	static List<TrimTexelMesh.Face> faces(ModelPart.Cube cube) {
		List<TrimTexelMesh.Face> faces = new ArrayList<>(cube.polygons.length);
		for (ModelPart.Polygon polygon : cube.polygons) {
			ModelPart.Vertex[] v = polygon.vertices;
			if (v.length != 4) {
				continue;
			}
			float[] xyz = new float[12];
			float[] uv = new float[8];
			for (int k = 0; k < 4; k++) {
				xyz[k * 3] = v[k].pos.x();
				xyz[k * 3 + 1] = v[k].pos.y();
				xyz[k * 3 + 2] = v[k].pos.z();
				uv[k * 2] = v[k].u;
				uv[k * 2 + 1] = v[k].v;
			}
			faces.add(new TrimTexelMesh.Face(xyz, uv, polygon.normal.x(), polygon.normal.y(), polygon.normal.z()));
		}
		return faces;
	}

	/**
	 * Emits the mesh. The shader's second vertex attribute is the piece's own coordinates (blocks, {@code uvScale} per
	 * mesh unit; 0 = unused, screen anchor): the anchored shader reads it instead of the screen position, so the stars ride
	 * on the piece.
	 */
	private static void emit(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh, float scale, float uvScale) {
		Matrix4f matrix = pose.pose();
		for (int i = 0; i < mesh.length; i += 3) {
			float x = mesh[i] * uvScale;
			float y = mesh[i + 1] * uvScale;
			float z = mesh[i + 2] * uvScale;
			consumer.vertex(matrix, mesh[i] * scale, mesh[i + 1] * scale, mesh[i + 2] * scale)
				.uv(x + z, y + 0.5f * (x - z))
				.endVertex();
		}
	}

	/**
	 * A GUI preview's drawing parameters: its scale (GUI pixels per block, from the entity pose), the player's FOV and
	 * window aspect for screen-anchored stars ({@code screenUv}), and the depth lift ({@link VoidedGuiView}).
	 */
	private record GuiView(float pxPerBlock, float fovDegrees, float aspect, boolean screenUv, float lift) {
		static GuiView of(PoseStack.Pose pose, boolean screenUv) {
			float pxPerBlock = pose.pose().getScale(new Vector3f()).y();
			Minecraft mc = Minecraft.getInstance();
			float aspect = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
			return new GuiView(pxPerBlock, mc.options.fov().get(), aspect, screenUv, VoidedGuiView.lift(pxPerBlock));
		}
	}

	/**
	 * {@link #emit} for a GUI preview: positions are posed here and lifted toward the viewer ({@code +z} under the GUI's
	 * orthographic projection, as vanilla's layering moves it); the UV is the virtual camera's screen coordinate for
	 * screen-anchored stars, else the piece's own coordinates.
	 */
	private static void emitGui(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh, float uvScale, GuiView view) {
		Matrix4f matrix = pose.pose();
		Vector3f p = new Vector3f();
		float[] screen = new float[2];
		for (int i = 0; i < mesh.length; i += 3) {
			matrix.transformPosition(mesh[i] / 16f, mesh[i + 1] / 16f, mesh[i + 2] / 16f, p);
			VertexConsumer vertex = consumer.vertex(p.x, p.y, p.z + view.lift());
			if (view.screenUv()) {
				VoidedGuiView.screenUv(p.x, p.y, view.pxPerBlock(), view.fovDegrees(), view.aspect(), screen);
				vertex.uv(screen[0], screen[1]).endVertex();
			} else {
				float x = mesh[i] * uvScale, y = mesh[i + 1] * uvScale, z = mesh[i + 2] * uvScale;
				vertex.uv(x + z, y + 0.5f * (x - z)).endVertex();
			}
		}
	}

	// ---- items -----------------------------------------------------------------------------------------------

	/**
	 * Draws the Voided layer for {@code baseTexture}'s opaque texels (an armor icon's trim layer or the dust icon) with the
	 * pose the item's own quads were drawn with. False (nothing drawn) if the shader or texture isn't available.
	 */
	public static boolean appendItemLayer(PoseStack poseStack, MultiBufferSource buffers, ResourceLocation baseTexture,
		TrimPalette palette, StyleEffect.EndPortal settings, ItemDisplayContext displayContext) {
		boolean armorAnchor = settings.anchor() == StyleEffect.EndPortal.Anchor.ARMOR;
		boolean gui = displayContext == ItemDisplayContext.GUI;
		// A GUI icon feeds screen-anchored stars the slot grain's coordinate via the anchor UV, so enlarged icons
		// (ScaledGuiItems) and slots share one grain, as on 26.3.
		boolean guiScreen = gui && !armorAnchor;
		Optional<float[]> colors = colors(palette, settings, armorAnchor || guiScreen);
		if (colors.isEmpty() || !routable()) {
			return false;
		}
		float[] mesh = ITEM_MESHES.getOrCreate(baseTexture, id -> mask(id).map(m -> TrimTexelMesh.itemSlab(m, ITEM_Z_BACK, ITEM_Z_FRONT)).orElse(null));
		if (mesh == null) {
			return false;
		}
		boolean flat = gui || orthographic();
		VoidedRoute route = route(flat);
		if (route == VoidedRoute.NONE) {
			return true;
		}
		if (route == VoidedRoute.PROJECTED) {
			VoidedProjected.Draw draw = displayContext.firstPerson() ? VoidedProjected.Draw.HAND : VoidedProjected.Draw.ITEM;
			for (VoidedProjected.Underlay under : VoidedProjected.Underlay.values()) {
				VoidedProjected.emitUnderlay(poseStack.last(), buffers.getBuffer(VoidedProjected.underlayType(under, draw)), mesh, 1f);
			}
			VoidedProjected.emit(poseStack.last(), buffers.getBuffer(VoidedProjected.colorType(colors.get(), draw)), mesh, 1f, 1f,
				colors.get());
			return true;
		}
		VertexConsumer consumer = buffers.getBuffer(VoidedPipeline.item(colors.get(), flat));
		if (guiScreen) {
			emitGuiItem(poseStack.last(), consumer, mesh);
		} else {
			emit(poseStack.last(), consumer, mesh, 1f, 1f);
		}
		return true;
	}

	/** {@link #emit} for a GUI icon: posed here, UV = the slot grain's star coordinate ({@link VoidedGuiView#itemUv}). */
	private static void emitGuiItem(PoseStack.Pose pose, VertexConsumer consumer, float[] mesh) {
		Matrix4f matrix = pose.pose();
		Vector3f p = new Vector3f();
		float[] screen = new float[2];
		float guiScale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		for (int i = 0; i < mesh.length; i += 3) {
			matrix.transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], p);
			VertexConsumer vertex = consumer.vertex(p.x, p.y, p.z);
			// In screen pixels, relative to the icon's origin, so a moving icon keeps its stars.
			VoidedGuiView.itemUv((p.x - matrix.m30()) * guiScale, (p.y - matrix.m31()) * guiScale, screen);
			vertex.uv(screen[0], screen[1]).endVertex();
		}
	}
}
