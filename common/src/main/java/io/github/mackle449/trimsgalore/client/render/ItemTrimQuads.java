package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * Item-icon trim quads: the extruded shape of a standalone runtime texture (a {@link CustomTrimTextureCache} entry).
 * With the {@linkplain #unitSprite() unit sprite} their UVs run over that whole texture; baked over an atlas sprite
 * instead they carry its UVs, which is what the glint samples. 1.20.1 quads hold no light or tint, so the style's
 * {@link Variant} is applied when they are drawn.
 *
 * <p>Quads are cached per texture id (and shape and sprite) and dropped when the cache releases that id (ids are
 * reused, see {@link IdPool}). Render thread only.
 */
public final class ItemTrimQuads {
	/** FaceBakery names it in its errors. */
	private static final ResourceLocation BAKED = TrimsGalore.id("custom_trim");
	private static TextureAtlasSprite unitSprite;

	/** How the quads take a style: tinted takes the look's color; {@code lightEmission} floors the block light. */
	public record Variant(boolean tinted, int lightEmission) {
		public static final Variant PLAIN = new Variant(false, 0);

		/** The variant a style look needs. */
		public static Variant of(StyleRenderer.Look look) {
			return new Variant(look.animated() || look.color() != -1, look.lightEmission());
		}
	}

	private record Key(TrimShape shape, TextureAtlasSprite sprite) {
	}

	private final Map<ResourceLocation, Map<Key, List<BakedQuad>>> byTexture = new HashMap<>();
	/** Overlay quads by texture id: they take the base trim's shape, whatever the frame. */
	private final Map<ResourceLocation, List<BakedQuad>> overlays = new HashMap<>();
	private final CustomTrimTextureCache cache;

	public ItemTrimQuads(CustomTrimTextureCache cache) {
		this.cache = cache;
		cache.addReleaseListener(id -> {
			byTexture.remove(id);
			overlays.remove(id);
		});
	}

	/**
	 * Quads over {@code sprite} shaped like a live cache entry; {@code pixels} supplies its image if the cache doesn't
	 * know its shape (not retained). A repainted texture keeps its quads while the new frame leaves the same texels clear.
	 */
	public List<BakedQuad> get(ResourceLocation textureId, TextureAtlasSprite sprite, Supplier<NativeImage> pixels) {
		TrimShape shape = cache.shape(textureId).orElseGet(() -> shapeOf(pixels.get()));
		return byTexture.computeIfAbsent(textureId, id -> new HashMap<>(4))
			.computeIfAbsent(new Key(shape, sprite), key -> bake(shape, sprite));
	}

	/**
	 * Quads for a live overlay frame texture, shaped like the trim it covers ({@code geometry}: the base trim's alpha,
	 * 0 = no quad), cached like trim quads until the cache releases the texture id.
	 */
	public List<BakedQuad> getOverlay(ResourceLocation textureId, CustomTrimTextureCache.AlphaMask geometry) {
		return overlays.computeIfAbsent(textureId, id -> {
			int[] argb = new int[geometry.alpha().length];
			for (int i = 0; i < argb.length; i++) {
				argb[i] = geometry.alpha()[i] << 24;
			}
			return bake(TrimShape.of(geometry.width(), geometry.height(), argb), unitSprite());
		});
	}

	private static TrimShape shapeOf(NativeImage image) {
		int width = image.getWidth();
		int[] argb = new int[width * image.getHeight()];
		for (int i = 0; i < argb.length; i++) {
			argb[i] = PixelImage.abgrToArgb(image.getPixelRGBA(i % width, i / width));
		}
		return TrimShape.of(width, image.getHeight(), argb);
	}

	private static List<BakedQuad> bake(TrimShape shape, TextureAtlasSprite sprite) {
		FaceBakery bakery = new FaceBakery();
		List<BakedQuad> quads = new ArrayList<>();
		for (ItemTrimGeometry.Face face : ItemTrimGeometry.faces(shape.width(), shape.height(),
				(x, y) -> shape.transparent().get(y * shape.width() + x))) {
			quads.add(bakery.bakeQuad(new Vector3f(face.from()), new Vector3f(face.to()),
				new BlockElementFace(null, -1, "", new BlockFaceUV(new float[] {face.u0(), face.v0(), face.u1(), face.v1()}, 0)),
				sprite, face.direction(), BlockModelRotation.X0_Y0, null, true, BAKED));
		}
		return quads;
	}

	/** Maps FaceBakery's sprite-relative UVs 1:1 onto a whole texture (u0 = v0 = 0, u1 = v1 = 1). */
	public static TextureAtlasSprite unitSprite() {
		if (unitSprite == null) {
			ResourceLocation id = TrimsGalore.id("custom_trim_unit");
			SpriteContents contents = new SpriteContents(id, new FrameSize(1, 1), new NativeImage(1, 1, false), AnimationMetadataSection.EMPTY);
			// TextureAtlasSprite's constructor is protected; an anonymous subclass is the only way to make one
			// outside an atlas. Atlas 1x1 at (0,0); the real shrink ratio divides by the atlas size, so none.
			unitSprite = new TextureAtlasSprite(id, contents, 1, 1, 0, 0) {
				@Override
				public float uvShrinkRatio() {
					return 0;
				}
			};
		}
		return unitSprite;
	}
}
