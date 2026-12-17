package io.github.mackle449.trimsgalore.gametest;

import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.station.TrimmingStationScreen;
import io.github.mackle449.trimsgalore.client.station.VanillaDesigns;
import io.github.mackle449.trimsgalore.client.tuner.DustTunerScreen;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.station.TrimmingStationMenu;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.trim.TunedDust;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Clean captures for the mod page gallery (no assertions beyond the screens opening): the station and tuner screens,
 * and 40-frame sequences (2 ticks = 100 ms apart) of one armor stand per style, plain dust and special dust.
 * Written to {@code build/run/clientGameTest/gallery}. Local only.
 */
public class GalleryClientGameTest implements FabricClientGameTest {
	private static final int WINDOW_W = 1920;
	private static final int WINDOW_H = 1080;
	private static final int GUI_SCALE = 4;
	private static final int FRAMES = 40;
	/** Narrow FOV, camera far back: little perspective distortion between the rows. */
	private static final int FOV = 30;
	private static final double DISTANCE = 11.8;

	private record Look(String style, String name, ResourceKey<TrimMaterial> material) {
	}

	private static final List<Look> LOOKS = List.of(
		new Look("slime", "Oozing", TrimMaterials.EMERALD),
		new Look("pulsing", "Pulsing", TrimMaterials.GOLD),
		new Look("twinkling", "Twinkling", TrimMaterials.LAPIS),
		new Look("magmatic", "Magmatic", TrimMaterials.REDSTONE),
		new Look("echoing", "Echoing", TrimMaterials.AMETHYST),
		new Look("gateway", "Gateway", TrimMaterials.DIAMOND),
		new Look("voided", "Voided", TrimMaterials.DIAMOND));

	@Override
	public void runTest(ClientGameTestContext context) {
		Path dir = FabricLoader.getInstance().getGameDir().resolve("gallery");
		int fov = context.computeOnClient(mc -> mc.options.fov().get());
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			try {
				context.getInput().resizeWindow(WINDOW_W, WINDOW_H);
				context.runOnClient(mc -> {
					mc.options.guiScale().set(GUI_SCALE);
					if (!mc.gui.hud.isHidden()) {
						mc.gui.hud.toggle();
					}
				});
				context.waitTicks(10);
				context.runOnClient(mc -> mc.resizeGui());
				world.getServer().runCommand("time set noon");
				world.getServer().runCommand("weather clear");
				station(context, world, dir);
				tuner(context, world, dir);
				stands(context, world, dir);
			} finally {
				context.runOnClient(mc -> {
					mc.options.guiScale().set(0);
					mc.options.fov().set(fov);
				});
			}
		}
		System.out.println("[Gallery] screenshots in " + dir);
	}

	private void station(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		open(context, world, TrimmingStations.BLOCK.defaultBlockState(), 3);
		context.waitForScreen(TrimmingStationScreen.class);
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).containerMenu
			.getSlot(TrimmingStationMenu.INPUT_SLOT).set(new ItemStack(TrimsGaloreItems.BLANK_TRIM_TEMPLATE)));
		context.waitTicks(5);
		context.clickScreenButton("Helmet");
		context.clickScreenButton("3D: Off");
		// Preview in a gold-and-white tuned dust, so the canvas and the stand show more than one hue.
		ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST);
		dust.set(TrimsGaloreComponents.TUNED, new TunedDust(TrimPalette.of(
			0xFFFFFFFF, 0xFFF4F4F4, 0xFFFFF0B0, 0xFFFFDC60, 0xFFF0C030, 0xFFD09818, 0xFFE8E8E8, 0xFF8A5A0C), Optional.empty()));
		context.runOnClient(mc -> {
			TrimmingStationScreen screen = (TrimmingStationScreen) mc.gui.screen();
			try {
				// The dust is picked from the journal tab in play; no test hook for it.
				Method choose = TrimmingStationScreen.class.getDeclaredMethod("chooseDust", ItemStack.class, Component.class, int.class);
				choose.setAccessible(true);
				choose.invoke(screen, dust, Component.literal("Gold"), 1);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			TrimPattern pattern = mc.level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE).value();
			screen.designEditor().load(VanillaDesigns.load(mc.getResourceManager(), pattern).orElseThrow(), Set.of(EquipmentSlot.HEAD));
		});
		screenShot(context, dir, "station");
		close(context);
	}

	private void tuner(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		open(context, world, DustTuners.BLOCK.defaultBlockState(), 2);
		context.waitForScreen(DustTunerScreen.class);
		context.waitTicks(5);
		context.runOnClient(mc -> ((DustTunerScreen) mc.gui.screen()).tunerPalette().load(new int[] {
			0xFFFFD0E4, 0xFFFF9CC4, 0xFFF0689E, 0xFFC84478, 0xFFC4F0B0, 0xFF84D070, 0xFF4CA044, 0xFF2C6C2C}));
		context.clickScreenButton("3D: Off");
		context.waitTicks(20);
		screenShot(context, dir, "tuner");
		close(context);
	}

	/** Places {@code block} ahead of the player and uses it, in survival with a near-empty inventory. */
	private void open(ClientGameTestContext context, TestSingleplayerContext world, net.minecraft.world.level.block.state.BlockState block, int ahead) {
		world.getServer().runCommand("gamemode survival @p");
		BlockPos pos = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			BlockPos p = player.blockPosition().south(ahead);
			player.level().setBlock(p, block, 3);
			player.teleportTo(player.level(), p.getX() + 0.5, p.getY(), p.getZ() - 1.1, Set.of(), 0f, 30f, false);
			Knowledge.setLevel(player, 100);
			return p;
		});
		context.waitTicks(10);
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.getInventory().clearContent();
			player.getInventory().setItem(0, new ItemStack(Items.IRON_HELMET));
			player.getInventory().setItem(1, new ItemStack(TrimsGaloreItems.TRIM_SHARDS, 4));
			player.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT));
			player.getInventory().setItem(10, new ItemStack(Items.DIAMOND));
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
			player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
		});
	}

	private static void close(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.player.closeContainer());
		context.waitTicks(5);
	}

	/** A screen shot with the cursor parked in the corner (hovers nothing) and no toasts. */
	private static void screenShot(ClientGameTestContext context, Path dir, String name) {
		context.getInput().setCursorPos(2, 2);
		context.waitTicks(10);
		context.runOnClient(mc -> mc.gui.toastManager().clear());
		shot(context, dir, name);
	}

	private static void shot(ClientGameTestContext context, Path dir, String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
	}

	/** Seven stands in two rows (4 over 3) before a stone brick wall, seen front-on. */
	private void stands(ClientGameTestContext context, TestSingleplayerContext world, Path dir) {
		world.getServer().runCommand("gamemode spectator @p");
		world.getServer().runCommand("kill @e[type=!player]");
		world.getServer().runCommand("effect give @p minecraft:night_vision infinite 0 true"); // flat, even light
		BlockPos base = world.getServer().computeOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			BlockPos b = player.blockPosition().east(40);
			for (int x = -12; x <= 12; x++) {
				for (int y = -1; y <= 10; y++) {
					player.level().setBlock(b.offset(x, y, 1), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				}
				for (int z = -13; z <= 0; z++) {
					player.level().setBlock(b.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
				}
			}
			// Camera: middle of the two rows (spectator eye height 1.62).
			player.teleportTo(player.level(), b.getX() + 0.5, b.getY() + 2.75 - 1.62, b.getZ() + 0.5 - DISTANCE, Set.of(), 0f, 0f, false);
			return b;
		});
		context.runOnClient(mc -> mc.options.fov().set(FOV));
		for (boolean special : new boolean[] {false, true}) {
			spawn(world, base, special);
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.runOnClient(mc -> mc.gui.toastManager().clear());
			for (int i = 0; i < FRAMES; i++) {
				shot(context, dir, String.format("%s_%03d", special ? "special" : "styles", i));
				context.waitTicks(2);
			}
		}
	}

	private void spawn(TestSingleplayerContext world, BlockPos base, boolean special) {
		world.getServer().runOnServer(server -> {
			ServerPlayer player = server.getPlayerList().getPlayers().get(0);
			player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(32)).forEach(ArmorStand::discard);
			Holder<TrimPattern> pattern = server.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
			EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
			net.minecraft.world.item.Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
			for (int i = 0; i < LOOKS.size(); i++) {
				Look look = LOOKS.get(i);
				Holder<TrimStyle> style = server.registryAccess().lookupOrThrow(TrimStyle.KEY)
					.getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(look.style())));
				PaletteSource palette = special ? new PaletteSource.None() : new PaletteSource.Blend(DustComposition.of(look.material()));
				// The camera looks south, so +x is screen left: first stand at the highest x.
				double x = i < 4 ? 3.0 - 2.0 * i : 2.0 - 2.0 * (i - 4);
				double y = i < 4 ? 3.0 : 0.0;
				ArmorStand stand = new ArmorStand(player.level(), base.getX() + 0.5 + x, base.getY() + y, base.getZ() + 0.5);
				stand.setNoGravity(true);
				stand.setYRot(180f);
				stand.setCustomName(Component.literal(look.name()));
				stand.setCustomNameVisible(true);
				for (int s = 0; s < slots.length; s++) {
					ItemStack armor = new ItemStack(iron[s]);
					armor.set(TrimsGaloreComponents.TRIM, new TrimsGaloreTrim(pattern, palette, Optional.of(style)));
					stand.setItemSlot(slots[s], armor);
				}
				player.level().addFreshEntity(stand);
			}
		});
	}
}
