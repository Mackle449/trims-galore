package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Services;
import java.lang.reflect.Method;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The only door to Iris (on Forge: Oculus, its fork, with the same classes), without depending on it: its public v0 API
 * ({@code IrisApi.getInstance()}) is looked up by reflection once. Everything answers "no Iris" when it is absent or the
 * API can't be reached.
 *
 * <p>Who asks: the lit parts of worn trims add an emissive pass ({@link ShaderGlow}); Voided routes its world draws ({@code VoidedRoute}).
 * 1.20.1's Iris and Oculus have no {@code assignPipeline}: they swap vanilla's shader getters for the pack's programs.
 *
 * <p>{@link #shaderPackInUse} is cached for {@link #RECHECK_NANOS} (about a frame): renderers ask per piece and per
 * item every frame, and a reflective call each time added up with several Voided wearers in view. A pack change reloads
 * shaders anyway, so a few milliseconds of lag never shows. Render thread only.
 */
public final class IrisCompat {
	/** Iris, as renderers care: not there, there without a shader pack, or drawing with one. */
	public enum State {
		ABSENT, NO_PACK, PACK
	}

	/** How long an answer is reused (5 ms: at most a frame at 200 fps). */
	static final long RECHECK_NANOS = 5_000_000L;

	private static Class<?> type;
	private static Object api;
	private static Method inUse;
	private static Method shadowPass;
	private static boolean resolved;
	private static boolean cached;
	private static long checkedAt;
	private static boolean everChecked;

	private IrisCompat() {
	}

	/** Oculus says it provides {@code iris}, which Forge 1.20.1 ignores: ask for both. */
	private static boolean loaded() {
		return Services.PLATFORM.isModLoaded("iris") || Services.PLATFORM.isModLoaded("oculus");
	}

	private static void resolve() {
		if (resolved) {
			return;
		}
		resolved = true;
		if (loaded()) {
			try {
				type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				api = type.getMethod("getInstance").invoke(null);
				inUse = type.getMethod("isShaderPackInUse");
				shadowPass = type.getMethod("isRenderingShadowPass");
			} catch (ReflectiveOperationException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Iris is loaded but its API is unreachable; assuming no shader pack", e);
				inUse = null;
			}
		}
	}

	/** Iris is loaded but can't be asked: what needs to know whether a pack draws falls back to the plain trim. */
	public static boolean unreachable() {
		resolve();
		return inUse == null && loaded();
	}

	public static State state() {
		boolean pack = shaderPackInUse();
		return inUse == null ? State.ABSENT : pack ? State.PACK : State.NO_PACK;
	}

	public static boolean shaderPackInUse() {
		resolve();
		if (inUse == null) {
			return false;
		}
		long now = Util.getNanos();
		if (everChecked && now - checkedAt < RECHECK_NANOS) {
			return cached;
		}
		everChecked = true;
		checkedAt = now;
		try {
			cached = (boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			cached = false;
		}
		return cached;
	}

	/**
	 * Iris batches entity draws and reorders them by type. It keeps vanilla's trim sheet after the armor under it by
	 * marking it a decal; our per-texture trim types need the same mark, or a trim is drawn first and painted over.
	 * Where another mod made armor transparent (see {@link #transparentArmor}), the decals after the transparent types.
	 * Call once per type, one {@code armorCutoutNoCull} or its decal twin made. Returns {@code type}.
	 */
	public static RenderType asDecal(RenderType type) {
		return mark(type, transparentArmor(type) ? "DECAL" : "OPAQUE_DECAL");
	}

	/**
	 * What draws over a trim (overlay, glow) is transparent, so it follows the trim by itself, unless armor is
	 * transparent too and the trim had to go last: then this must as well. Call once per type. Returns {@code type}.
	 */
	public static RenderType overTrim(RenderType type, ResourceLocation texture) {
		return transparentArmor(RenderType.armorCutoutNoCull(texture)) ? mark(type, "DECAL") : type;
	}

	/**
	 * Keeps what is requested next (a trim's overlay and glow) after {@code trim}, which {@link #overTrim} put in the same
	 * order class; run the result when done. Does nothing while armor is opaque.
	 */
	public static Runnable overTrimInOrder(MultiBufferSource buffers, RenderType trim) {
		return transparentArmor(trim) ? inOrder(buffers, trim) : NOTHING;
	}

	/**
	 * Whether Iris sorts {@code armor}, an {@code armorCutoutNoCull} type, with the transparent ones. Vanilla's is opaque;
	 * Shoulder Surfing Reloaded makes it translucent to fade the player. False without Iris.
	 */
	private static boolean transparentArmor(RenderType armor) {
		if (!orderClassResolved) {
			orderClassResolved = true;
			if (loaded()) {
				try {
					orderClass = Class.forName("net.irisshaders.batchedentityrendering.impl.BlendingStateHolder")
						.getMethod("getTransparencyType");
				} catch (ReflectiveOperationException | RuntimeException e) {
					TrimsGalore.LOGGER.warn("Could not ask Iris how it orders armor; another mod's see-through armor may hide some trims", e);
				}
			}
		}
		try {
			return orderClass != null && !orderClass.invoke(armor).toString().startsWith("OPAQUE");
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}

	private static Method orderClass;
	private static boolean orderClassResolved;

	/**
	 * A type built with {@code RenderType}'s constructor is transparent to Iris's batching; this one draws with the opaque
	 * types, before every transparent one. Call once per type. Returns {@code type}.
	 */
	public static RenderType asOpaque(RenderType type) {
		return mark(type, "OPAQUE");
	}

	private static RenderType mark(RenderType type, String order) {
		if (loaded()) {
			try {
				Class<?> holder = Class.forName("net.irisshaders.batchedentityrendering.impl.BlendingStateHolder");
				Class<?> kind = Class.forName("net.irisshaders.batchedentityrendering.impl.TransparencyType");
				holder.getMethod("setTransparencyType", kind).invoke(type, kind.getField(order).get(null));
			} catch (ReflectiveOperationException | RuntimeException e) {
				TrimsGalore.LOGGER.warn("Could not mark a trim render type for Iris; shaders may hide some trims", e);
			}
		}
		return type;
	}

	/**
	 * Iris orders a frame's render types itself, keeping the request order only inside a "group". Its hand pass has none
	 * (and ignores {@code endBatch}), and an entity's one group also records layer -> the next item's base, a cycle it may
	 * break the wrong way; either draws a layer before its own base, which then paints over it. Gives this item a group
	 * of its own with {@code base} first, so what is requested next draws after it; run the result when done. Does
	 * nothing without Iris, or once Iris's internals have turned out to differ.
	 */
	public static Runnable inOrder(MultiBufferSource buffers, RenderType base) {
		if (!groupsResolved) {
			groupsResolved = true;
			if (loaded()) {
				groups = Groups.find("net.irisshaders.batchedentityrendering.impl.Groupable");
			}
		}
		return groups == null ? NOTHING : groups.open(buffers, () -> buffers.getBuffer(base));
	}

	private static final Runnable NOTHING = () -> { };
	private static Groups groups;
	private static boolean groupsResolved;

	/** Iris's {@code Groupable}, looked up once. A failure anywhere is logged once and turns grouping off. */
	static final class Groups {
		private final Class<?> type;
		private final Method start;
		private final Method end;
		private final Method maybeStart;
		private boolean off;

		private Groups(Class<?> type) throws NoSuchMethodException {
			this.type = type;
			start = type.getMethod("startGroup");
			end = type.getMethod("endGroup");
			maybeStart = type.getMethod("maybeStartGroup");
		}

		/** Null (with one warning) if {@code name} or one of its methods is not there. */
		static Groups find(String name) {
			try {
				return new Groups(Class.forName(name));
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				warn(e);
				return null;
			}
		}

		/** Starts {@code buffers}' own group and runs {@code first} in it; run the result to end it. */
		Runnable open(Object buffers, Runnable first) {
			if (off || !type.isInstance(buffers)) {
				return NOTHING;
			}
			boolean outer;
			try {
				outer = !(boolean) maybeStart.invoke(buffers);
				if (outer) {
					end.invoke(buffers);
					start.invoke(buffers);
				}
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				fail(e);
				return NOTHING;
			}
			first.run();
			return () -> {
				try {
					end.invoke(buffers);
					if (outer) {
						start.invoke(buffers);
					}
				} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
					fail(e);
				}
			};
		}

		boolean off() {
			return off;
		}

		private void fail(Throwable e) {
			off = true;
			warn(e);
		}

		private static void warn(Throwable e) {
			TrimsGalore.LOGGER.warn("Could not group an item's draws for Iris; shaders may hide some held trims", e);
		}
	}

	private static Object renderingState;
	private static Method getItemId;
	private static Method setItemId;
	private static boolean itemIdResolved;

	/**
	 * Iris tells a pack what it draws by item id: around each armor piece the armor's, and inside vanilla's
	 * {@code renderTrim}, which we replace, the trim's own. Ours would keep the armor's id and be shaded as it (glossy
	 * diamond). Gives what is drawn next the unmapped-trim id our trims get on 26.3; run the result when done. Does
	 * nothing without Iris.
	 */
	public static Runnable asTrim() {
		if (!itemIdResolved) {
			itemIdResolved = true;
			if (loaded()) {
				try {
					Class<?> state = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
					renderingState = state.getField("INSTANCE").get(null);
					getItemId = state.getMethod("getCurrentRenderedItem");
					setItemId = state.getMethod("setCurrentRenderedItem", int.class);
				} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
					itemIdFailed(e);
				}
			}
		}
		if (setItemId == null) {
			return NOTHING;
		}
		Object before;
		try {
			before = getItemId.invoke(renderingState);
			setItemId.invoke(renderingState, -1);
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
			itemIdFailed(e);
			return NOTHING;
		}
		return () -> {
			try {
				setItemId.invoke(renderingState, before);
			} catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
				itemIdFailed(e);
			}
		};
	}

	private static void itemIdFailed(Throwable e) {
		setItemId = null;
		TrimsGalore.LOGGER.warn("Could not tell Iris a trim is being drawn; shaders may shade trims like the armor", e);
	}

	/** Whether Iris is drawing its shadow map now (never cached: it flips within a frame). */
	public static boolean renderingShadowPass() {
		resolve();
		if (inUse == null) {
			return false;
		}
		try {
			return (boolean) shadowPass.invoke(api);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return false;
		}
	}
}
