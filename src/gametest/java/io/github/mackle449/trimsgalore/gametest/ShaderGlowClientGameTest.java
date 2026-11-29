package io.github.mackle449.trimsgalore.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextures;
import io.github.mackle449.trimsgalore.client.render.IrisCompat;
import io.github.mackle449.trimsgalore.client.render.PixelImage;
import io.github.mackle449.trimsgalore.client.render.ShaderGlow;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;

/**
 * Glowing trims under a shader pack, run alone by {@code ./gradlew runClientGameTest -Pshaders} (Sodium + Iris +
 * Complementary Reimagined). Armor stands at night against a black wall: with shaders off the emissive pass is never
 * submitted and shots with it enabled and disabled are compared; with the pack on, each scene is shot without the pass
 * ("before") and with it ("after", plus stronger values to tune {@link ShaderGlow#STRENGTH}). Screenshots go to
 * {@code shader-screenshots/}. Iris is reached by reflection: it is not a compile dependency.
 */
public class ShaderGlowClientGameTest implements FabricClientGameTest {
	/** Set by build.gradle under {@code -Pshaders}: the shader pack zip to load. */
	static final String PACK_PROPERTY = "trimsgalore.shaderpack";

	/** One armor stand: its trim's material, style (null = none), glow, and whether it wears a drawn design. */
	private record Look(String name, ResourceKey<TrimMaterial> material, String style, boolean glow, boolean design) {
	}

	private static final List<Look> GROUP_A = List.of(
		new Look("diamond_no_glow", TrimMaterials.DIAMOND, null, false, false),
		new Look("diamond_pulsing_glow", TrimMaterials.DIAMOND, "pulsing", true, false),
		new Look("redstone_glow", TrimMaterials.REDSTONE, null, true, false),
		new Look("gold_twinkling_glow", TrimMaterials.GOLD, "twinkling", true, false),
		new Look("emerald_design_glow", TrimMaterials.EMERALD, null, true, true));
	private static final List<Look> GROUP_B = List.of(
		new Look("gold_magmatic_glow", TrimMaterials.GOLD, "magmatic", true, false),
		new Look("amethyst_gateway_glow", TrimMaterials.AMETHYST, "gateway", true, false),
		new Look("emerald_slime_glow", TrimMaterials.EMERALD, "slime", true, false),
		new Look("lapis_echoing_glow", TrimMaterials.LAPIS, "echoing", true, false),
		new Look("amethyst_voided_glow", TrimMaterials.AMETHYST, "voided", true, false));

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private final List<String> failures = new ArrayList<>();
	private final List<String> notes = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			try {
				run(context, world);
			} finally {
				StyleRenderer.overrideClock(null);
				ShaderGlow.overrideStrength(null);
				context.runOnClient(mc -> {
					setShaders(false);
					CustomTrimTextures.cache().clear();
				});
			}
		}
		String report = String.join("; ", notes);
		System.out.println("[ShaderGlow] " + report);
		if (!failures.isEmpty()) {
			throw new AssertionError("Shader glow check FAILED: " + failures.size() + " problem(s). " + report + "\n  " + String.join("\n  ", failures));
		}
	}

	private void run(ClientGameTestContext context, TestSingleplayerContext world) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("shader-screenshots");
		context.getInput().resizeWindow(1600, 900);
		context.runOnClient(mc -> {
			mc.options.cloudStatus().set(CloudStatus.OFF);
			if (!mc.gui.hud.isHidden()) {
				mc.gui.hud.toggle();
			}
		});
		world.getServer().runCommand("time set midnight");
		world.getServer().runCommand("weather clear");
		world.getServer().runCommand("gamemode spectator @p");
		BlockPos origin = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			BlockPos at = BlockPos.containing(player.getX(), player.getY(), player.getZ());
			for (int x = -9; x <= 9; x++) {
				for (int y = 0; y <= 5; y++) {
					player.level().setBlockAndUpdate(at.offset(x, y, 5), Blocks.CONCRETE.black().defaultBlockState());
				}
				for (int z = -1; z <= 4; z++) {
					player.level().setBlockAndUpdate(at.offset(x, -1, z), Blocks.CONCRETE.black().defaultBlockState());
				}
			}
			for (int i = 0; i < GROUP_A.size(); i++) {
				ArmorStand stand = new ArmorStand(player.level(), at.getX() + 0.5 + standX(i), at.getY(), at.getZ() + 3.5);
				stand.setNoGravity(true);
				stand.setYRot(180f);
				stand.addTag("shader_glow_" + i);
				player.level().addFreshEntity(stand);
			}
			return at;
		});
		StyleRenderer.overrideClock(10.0);

		// ---- shaders off (Iris loaded, no pack): the pass must never be submitted ----
		wideCamera(world, origin);
		equip(world, GROUP_A);
		context.waitTicks(100);
		check(context.computeOnClient(mc -> IrisCompat.state()) == IrisCompat.State.NO_PACK, "expected Iris with no pack at start");
		long before = ShaderGlow.submitted();
		PixelImage offEnabled = shot(context, dir, "off_groupA_pass_enabled");
		ShaderGlow.overrideStrength(0f);
		context.waitTicks(10);
		PixelImage offDisabled = shot(context, dir, "off_groupA_pass_disabled");
		ShaderGlow.overrideStrength(null);
		check(ShaderGlow.submitted() == before, "the pass was submitted with shaders off");
		notes.add("shaders off: " + (ShaderGlow.submitted() - before) + " passes submitted; enabled vs disabled on the stands: "
			+ stands(offDisabled, offEnabled).describe());

		// ---- pack on ----
		installPack(context);
		context.runOnClient(mc -> setShaders(true));
		context.waitTicks(200);
		boolean packOn = context.computeOnClient(mc -> IrisCompat.state() == IrisCompat.State.PACK);
		check(packOn, "the shader pack is not in use after enabling it (see the log)");
		if (packOn) {
			for (int group = 0; group < 2; group++) {
				String name = group == 0 ? "groupA" : "groupB";
				equip(world, group == 0 ? GROUP_A : GROUP_B);
				wideCamera(world, origin);
				context.waitTicks(40);
				packShot(context, dir, "pack_" + name + "_before", 0f);
				long submitted = ShaderGlow.submitted();
				packShot(context, dir, "pack_" + name + "_after", null);
				check(ShaderGlow.submitted() > submitted, name + ": no emissive pass was submitted with the pack on");
				packShot(context, dir, "pack_" + name + "_strength100", 1f);
			}
			equip(world, GROUP_A);
			closeCamera(world, origin, 1);
			context.waitTicks(40);
			packShot(context, dir, "pack_pulsing_before", 0f);
			packShot(context, dir, "pack_pulsing_after", null);
			packShot(context, dir, "pack_pulsing_strength070", 0.7f);
			packShot(context, dir, "pack_pulsing_strength100", 1f);
		}

		// ---- shaders off again ----
		ShaderGlow.overrideStrength(null);
		context.runOnClient(mc -> setShaders(false));
		wideCamera(world, origin);
		equip(world, GROUP_A);
		context.waitTicks(100);
		long after = ShaderGlow.submitted();
		PixelImage offAgain = shot(context, dir, "off_again_groupA");
		check(ShaderGlow.submitted() == after, "the pass was submitted after shaders were switched off");
		notes.add("shaders off again vs first off shot on the stands: " + stands(offEnabled, offAgain).describe());
		notes.add("screenshots in " + dir);
	}

	private void check(boolean ok, String failure) {
		if (!ok) {
			failures.add(failure);
		}
	}

	/** Stand {@code i}'s offset: the first of a group on the screen's left (the camera looks toward +z). */
	private static double standX(int i) {
		return 2.6 - 1.3 * i;
	}

	private static void wideCamera(TestSingleplayerContext world, BlockPos origin) {
		camera(world, origin.getX() + 0.5, origin.getY() + 0.1, origin.getZ() + 0.2, 10f);
	}

	private static void closeCamera(TestSingleplayerContext world, BlockPos origin, int stand) {
		camera(world, origin.getX() + 0.5 + standX(stand), origin.getY() - 0.1, origin.getZ() + 1.7, 14f);
	}

	private static void camera(TestSingleplayerContext world, double x, double y, double z, float pitch) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.teleportTo(player.level(), x, y, z, Set.of(), 0f, pitch, false);
		});
	}

	private static void equip(TestSingleplayerContext world, List<Look> looks) {
		TrimDesign design = DesignClientGameTest.design(false);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			var registries = server.registryAccess();
			var silence = registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
			for (ArmorStand stand : player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(12))) {
				for (int i = 0; i < looks.size(); i++) {
					if (!stand.entityTags().contains("shader_glow_" + i)) {
						continue;
					}
					Look look = looks.get(i);
					var material = registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(look.material()).value();
					var style = Optional.ofNullable(look.style()).map(s -> (net.minecraft.core.Holder<TrimStyle>) registries
						.lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(s))));
					for (EquipmentSlot slot : SLOTS) {
						ItemStack stack = new ItemStack(switch (slot) {
							case HEAD -> Items.IRON_HELMET;
							case CHEST -> Items.IRON_CHESTPLATE;
							case LEGS -> Items.IRON_LEGGINGS;
							default -> Items.IRON_BOOTS;
						});
						PatternSource pattern = look.design()
							? new PatternSource.Design(design.partFor(slot).orElseThrow()) : new PatternSource.Vanilla(silence);
						stack.set(TrimsGaloreComponents.TRIM,
							new TrimsGaloreTrim(pattern, new PaletteSource.Ref(material.paletteId()), style, look.glow()));
						stand.setItemSlot(slot, stack);
					}
				}
			}
		});
	}

	private static void installPack(ClientGameTestContext context) {
		Path source = Path.of(System.getProperty(PACK_PROPERTY));
		context.runOnClient(mc -> {
			try {
				Path target = FabricLoader.getInstance().getGameDir().resolve("shaderpacks").resolve(source.getFileName());
				Files.createDirectories(target.getParent());
				Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
				Object config = Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
				config.getClass().getMethod("setShaderPackName", String.class).invoke(config, target.getFileName().toString());
			} catch (IOException | ReflectiveOperationException e) {
				throw new IllegalStateException("Cannot install the shader pack " + source, e);
			}
		});
	}

	/** Iris's public API: switches shaders on or off and reloads. Render thread. */
	private static void setShaders(boolean on) {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
			Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
				.getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Cannot switch shaders", e);
		}
	}

	/** A shot at a pass strength (0 = no pass, null = the shipped one), after the pack's temporal filters settle. */
	private static void packShot(ClientGameTestContext context, Path dir, String name, Float strength) {
		ShaderGlow.overrideStrength(strength);
		context.waitTicks(30);
		shot(context, dir, name);
	}

	/** The middle of the screen, where the stands are. */
	private static PixelImage.Diff stands(PixelImage a, PixelImage b) {
		int x = a.width() * 5 / 100;
		int y = a.height() * 30 / 100;
		return PixelImage.compareRegion(a, x, y, b, x, y, a.width() * 90 / 100, a.height() * 55 / 100);
	}

	private static PixelImage shot(ClientGameTestContext context, Path dir, String name) {
		Path file = context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
		try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
			int[] argb = new int[image.getWidth() * image.getHeight()];
			for (int y = 0; y < image.getHeight(); y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					argb[y * image.getWidth() + x] = image.getPixel(x, y);
				}
			}
			return new PixelImage(image.getWidth(), image.getHeight(), argb);
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read screenshot " + file, e);
		}
	}
}
