package io.github.mackle449.trimsgalore.trim;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.tuner.TunerSettingLines;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The line rules of the short and Shift tooltips. */
class TrimTooltipTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@AfterEach
	void restore() {
		TrimTooltip.view = new TooltipView() {
		};
		TrimResolver.setShowDrawnTrims(true);
	}

	@SafeVarargs
	private static DustComposition blend(ResourceKey<TrimMaterial>... materials) {
		return DustComposition.blend(java.util.Arrays.stream(materials).map(DustComposition::of).toList());
	}

	@Test
	void fourMaterialsAreAllListedAndFiveAreCut() {
		HolderLookup.Provider registries = VanillaRegistries.createLookup();
		List<Component> four = blend(TrimMaterials.GOLD, TrimMaterials.IRON, TrimMaterials.COPPER, TrimMaterials.LAPIS)
			.lines(registries, false);
		assertEquals(4, four.size());
		DustComposition five = blend(TrimMaterials.GOLD, TrimMaterials.IRON, TrimMaterials.COPPER, TrimMaterials.LAPIS,
			TrimMaterials.EMERALD);
		List<Component> cut = five.lines(registries, false);
		assertEquals(4, cut.size());
		assertEquals(Component.translatable(DustComposition.MORE_KEY, 2).withStyle(net.minecraft.ChatFormatting.GRAY), cut.get(cut.size() - 1));
		assertEquals(5, five.lines(registries, true).size());
	}

	private static JsonObject style(String name) throws IOException {
		return JsonParser.parseString(Files.readString(
			Path.of("../common/src/main/resources/data/trimsgalore/trimsgalore/trim_style/" + name + ".json"))).getAsJsonObject();
	}

	private static StyleEffect effect(JsonObject style) {
		return StyleEffect.CODEC.parse(JsonOps.INSTANCE, style.get("effect")).getOrThrow(false, error -> { });
	}

	private static Map<String, StyleParamSpec> specs(JsonObject style) {
		return StyleParamSpec.MAP.parse(JsonOps.INSTANCE, style.get("params")).getOrThrow(false, error -> { });
	}

	@Test
	void styleAndGlowShareALine() throws IOException {
		JsonObject json = style("twinkling");
		Holder<TrimStyle> style = Holder.direct(new TrimStyle(Ingredient.of(Items.STICK), effect(json), Component.literal("Twinkling")));
		assertEquals(List.of(TrimStyle.TOOLTIP_KEY, ", ", TrimStyle.GLOW_KEY), parts(TrimTooltip.styleLine(Optional.of(style), true)));
		assertEquals(List.of(TrimStyle.TOOLTIP_KEY), parts(TrimTooltip.styleLine(Optional.of(style), false)));
		assertEquals(List.of(TrimStyle.GLOW_KEY), parts(TrimTooltip.styleLine(Optional.empty(), true)));
		assertEquals(Optional.empty(), TrimTooltip.styleLine(Optional.empty(), false));
	}

	/** The line's own key, then what was appended to it (no lang files here: keys show). */
	private static List<String> parts(Optional<Component> line) {
		Component c = line.orElseThrow();
		List<String> parts = new ArrayList<>();
		parts.add(c.plainCopy().getString());
		c.getSiblings().forEach(s -> parts.add(s.getString()));
		return parts;
	}

	private static List<String> settings(String name, Map<String, StyleParams.Value> values) throws IOException {
		JsonObject json = style(name);
		return TunerSettingLines.of(effect(json), specs(json), Optional.of(new StyleParams(values))).stream()
			.map(TrimTooltipTest::keys).toList();
	}

	private static String keys(Component line) {
		Object[] args = ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getArgs();
		return java.util.Arrays.stream(args)
			.map(a -> ((Component) a).getString().replace("screen.trimsgalore.tuner.ctl.", ""))
			.collect(java.util.stream.Collectors.joining(": "));
	}

	@Test
	void onlyChangedSettingsAreListed() throws IOException {
		StyleParams.Value one = new StyleParams.Value.Num(1);
		StyleParams.Value zero = new StyleParams.Value.Num(0);
		assertEquals(List.of(), settings("twinkling", Map.of("glow", one, "color_shade", new StyleParams.Value.Num(0))));
		// The shade row shows only while the color is a palette shade.
		assertEquals(List.of(), settings("twinkling", Map.of("color_shade", new StyleParams.Value.Num(3))));
		assertEquals(List.of("sparkle_color: sparkle_color.palette", "color_shade: background.shade_3"), settings("twinkling",
			Map.of("color", new StyleParams.Value.Text("palette"), "color_shade", new StyleParams.Value.Num(3))));
		assertEquals(List.of("blooms_on: bloom_footsteps, bloom_sounds"),
			settings("echoing", Map.of("bloom_attacks", zero, "bloom_hurt", zero)));
		assertEquals(List.of("blooms_on: item.trimsgalore.tooltip.none"), settings("echoing",
			Map.of("bloom_attacks", zero, "bloom_hurt", zero, "bloom_footsteps", zero, "bloom_sounds", zero)));
		assertEquals(List.of("idle_pulse: 2"), settings("echoing", Map.of("idle_pulse_ticks", new StyleParams.Value.Num(40))));
	}

	@Test
	void aHiddenDrawingGivesNoDesignCode() {
		TrimDesign design = new TrimDesign(Optional.of("Rude"), Cells.empty().with(22, 24, Cells.DRAWN), Cells.empty());
		TrimsGaloreTrim trim = new TrimsGaloreTrim(new PatternSource.Design(design),
			new PaletteSource.Ref(TrimsGalore.id("any")), Optional.empty());
		assertEquals(List.of(design.toShareCode()), TrimTooltip.share(trim, net.minecraft.world.item.ItemStack.EMPTY).codes());
		TrimResolver.setShowDrawnTrims(false);
		assertEquals(List.of(), TrimTooltip.share(trim, net.minecraft.world.item.ItemStack.EMPTY).codes());
	}
}
