package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Quadrant;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Vector3fc;

/**
 * Item-icon trim quads that sample a standalone runtime texture (a {@link CustomTrimTextureCache} entry)
 * instead of the items atlas. Each quad's {@link BakedQuad.MaterialInfo} carries
 * {@code RenderTypes.itemCutout(textureId)} (and the glint variants), and vanilla's item renderer picks the
 * render type per quad, so these draw through the normal item path with no mixin.
 *
 * <p>Quads are cached per texture id and dropped when the cache releases that id (ids are reused, see
 * {@link IdPool}). Render thread only.
 */
public final class ItemTrimQuads {
	/** Maps FaceBakery's sprite-relative UVs 1:1 onto a whole texture (u0 = v0 = 0, u1 = v1 = 1). */
	private static TextureAtlasSprite unitSprite;

	private static final ModelBaker.Interner NO_INTERNING = new ModelBaker.Interner() {
		@Override
		public Vector3fc vector(Vector3fc vector) {
			return vector;
		}

		@Override
		public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo info) {
			return info;
		}
	};

	public record Baked(ItemQuads quads, Supplier<Vector3fc[]> extents) {
	}

	private final Map<Identifier, Baked> byTexture = new HashMap<>();

	public ItemTrimQuads(CustomTrimTextureCache cache) {
		cache.addReleaseListener(byTexture::remove);
	}

	/** Quads for a live cache entry; {@code pixels} supplies the entry's image on first use (not retained). */
	public Baked get(Identifier textureId, Supplier<NativeImage> pixels) {
		return byTexture.computeIfAbsent(textureId, id -> bake(id, pixels.get()));
	}

	public static Baked bake(Identifier textureId, NativeImage image) {
		boolean translucent = hasTranslucentPixels(image);
		BakedQuad.MaterialInfo material = new BakedQuad.MaterialInfo(
			unitSprite(),
			translucent ? ChunkSectionLayer.TRANSLUCENT : ChunkSectionLayer.CUTOUT,
			translucent ? RenderTypes.itemTranslucent(textureId) : RenderTypes.itemCutout(textureId),
			translucent ? RenderTypes.itemTranslucentGlint(textureId) : RenderTypes.itemCutoutGlint(textureId),
			translucent ? RenderTypes.itemTranslucentGlintSpecial(textureId) : RenderTypes.itemCutoutGlintSpecial(textureId),
			-1, // untinted: the palette is already baked into the texture
			null,
			0);
		List<BakedQuad> quads = new ArrayList<>();
		for (ItemTrimGeometry.Face face : ItemTrimGeometry.faces(image.getWidth(), image.getHeight(),
			(x, y) -> ARGB.alpha(image.getPixel(x, y)) == 0)) {
			quads.add(FaceBakery.bakeQuad(NO_INTERNING, face.from(), face.to(),
				new CuboidFace.UVs(face.u0(), face.v0(), face.u1(), face.v1()), Quadrant.R0, material,
				face.direction(), BlockModelRotation.IDENTITY, null));
		}
		Vector3fc[] extents = CuboidItemModelWrapper.computeExtents(quads);
		return new Baked(ItemQuads.split(quads), () -> extents);
	}

	private static boolean hasTranslucentPixels(NativeImage image) {
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int alpha = ARGB.alpha(image.getPixel(x, y));
				if (alpha != 0 && alpha != 255) {
					return true;
				}
			}
		}
		return false;
	}

	private static TextureAtlasSprite unitSprite() {
		if (unitSprite == null) {
			Identifier id = TrimsGalore.id("custom_trim_unit");
			SpriteContents contents = new SpriteContents(id, new FrameSize(1, 1), new NativeImage(1, 1, false));
			// TextureAtlasSprite's constructor is protected; an anonymous subclass is the only way to make one
			// outside an atlas. Atlas 1x1 at (0,0), no padding => u0 = v0 = 0 and u1 = v1 = 1.
			unitSprite = new TextureAtlasSprite(id, contents, 1, 1, 0, 0, 0) {
			};
		}
		return unitSprite;
	}
}
