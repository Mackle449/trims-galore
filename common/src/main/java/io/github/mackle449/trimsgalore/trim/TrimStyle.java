package io.github.mackle449.trimsgalore.trim;

import io.github.mackle449.trimsgalore.Codecs;
import net.minecraft.util.ExtraCodecs;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Unit;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryFixedCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * A trim style, loaded from {@code data/<ns>/trimsgalore/trim_style/<name>.json} into the synced dynamic registry
 * {@link #KEY}. {@code additive} is the item(s) that give dust this style at the mortar; {@code effect} is how it
 * looks (code, see {@link StyleEffect}); {@code description} names it in tooltips. {@code gem_dust} (optional) is what
 * the mortar's stylish gem recipe writes on the dust: only that recipe reads it, the dust
 * itself is ordinary tuned dust. {@code params} (optional) declares the ranges of the style's advanced options a trim
 * may set in {@code style_params} ({@link StyleParams}).
 */
public record TrimStyle(Ingredient additive, StyleEffect effect, Component description, Optional<GemDust> gemDust,
		Map<String, StyleParamSpec> params) {
	public static final ResourceKey<Registry<TrimStyle>> KEY = ResourceKey.createRegistryKey(TrimsGalore.id("trim_style"));

	/** The colors and settings the gem recipe writes on this style's dust. */
	public record GemDust(TrimPalette palette, Optional<StyleParams> params) {
		public static final Codec<GemDust> CODEC = RecordCodecBuilder.create(i -> i.group(
			TrimPalette.CODEC.fieldOf("palette").forGetter(GemDust::palette),
			Codecs.strictOptionalField("params", StyleParams.CODEC).forGetter(GemDust::params)
		).apply(i, GemDust::new));
	}

	/** 1.20.1's ingredient is JSON only; same form as 1.21.1's codec (an item, a tag or a list). */
	private static final Codec<Ingredient> INGREDIENT = ExtraCodecs.JSON.comapFlatMap(json -> {
		try {
			return DataResult.success(Ingredient.fromJson(json));
		} catch (RuntimeException e) {
			return DataResult.error(() -> "Bad ingredient " + json + ": " + e.getMessage());
		}
	}, Ingredient::toJson);

	public static final Codec<TrimStyle> DIRECT_CODEC = RecordCodecBuilder.<TrimStyle>create(i -> i.group(
		INGREDIENT.fieldOf("additive").forGetter(TrimStyle::additive),
		StyleEffect.CODEC.fieldOf("effect").forGetter(TrimStyle::effect),
		ExtraCodecs.COMPONENT.fieldOf("description").forGetter(TrimStyle::description),
		Codecs.strictOptionalField("gem_dust", GemDust.CODEC).forGetter(TrimStyle::gemDust),
		// Step 1 declared these in every style JSON but never decoded them, so in game every style_params was clamped away.
		Codecs.strictOptionalField("params", StyleParamSpec.MAP, Map.of()).forGetter(TrimStyle::params)
	).apply(i, TrimStyle::new));

	public TrimStyle {
		params = Map.copyOf(params);
	}

	public TrimStyle(Ingredient additive, StyleEffect effect, Component description) {
		this(additive, effect, description, Optional.empty(), Map.of());
	}

	/** A style by registry id: a plain id string on disk, which is what the trim and dust components store. */
	public static final Codec<Holder<TrimStyle>> CODEC = RegistryFixedCodec.create(KEY);

	/**
	 * The removed Glowing style's id. Old items and saves may still name it; it now reads as "glow on, no style"
	 * (migration in {@link #LENIENT} and {@link TrimStyleComponent#CODEC}; see architecture.md).
	 */
	public static final ResourceLocation LEGACY_GLOWING_ID = TrimsGalore.id("glowing");

	/** Decodes only {@link #LEGACY_GLOWING_ID} (to unit); encodes it back. */
	public static final Codec<Unit> LEGACY_GLOWING = Codecs.validate(ResourceLocation.CODEC,
			id -> id.equals(LEGACY_GLOWING_ID) ? DataResult.success(id) : DataResult.error(() -> "not the legacy glowing style"))
		.xmap(id -> Unit.INSTANCE, unit -> LEGACY_GLOWING_ID);

	/** A style id as stored: left = the legacy glowing marker, right = a real style. */
	public static final Codec<Either<Unit, Holder<TrimStyle>>> LENIENT = Codec.either(LEGACY_GLOWING, CODEC);

	/** The "Glow" line on dust and trimmed armor with glow on. */
	public static final String GLOW_KEY = "item.trimsgalore.glow";

	/** The tooltip line for glow on. */
	public static Component glowLine() {
		return Component.translatable(GLOW_KEY).withStyle(ChatFormatting.GRAY);
	}

	/** The "Style: ..." line on dust and trimmed armor. */
	public static final String TOOLTIP_KEY = "item.trimsgalore.style";

	public Component tooltipLine() {
		return Component.translatable(TOOLTIP_KEY, description).withStyle(ChatFormatting.GRAY);
	}
}
