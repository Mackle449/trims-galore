package io.github.mackle449.trimsgalore.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.item.TrimsGaloreItems;
import io.github.mackle449.trimsgalore.knowledge.Knowledge;
import io.github.mackle449.trimsgalore.mortar.Mortars;
import io.github.mackle449.trimsgalore.station.TrimmingStations;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.DustComposition;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.PatternSource;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimDesign;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimStyleComponent;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import io.github.mackle449.trimsgalore.tuner.DustTuners;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPattern;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Dev only: {@code /trimsgalore dev_scene} builds the loader match scene at the executor's block (the origin), the same on
 * every loader: 9 armor stands in full diamond armor facing south (untrimmed, vanilla Silence/iron, then the gallery's 7
 * looks as dust trims), 8 item frames on the floor (a plain dust, then one dust per look), and the mortar, trimming
 * station and dust tuner. With the literal {@code shaders} it adds 3 more stands continuing the first row (x 18.5, 20.5,
 * 22.5): Glow, Voided gem and Voided armor-anchored, for shader pack shots. Noon, clear.
 *
 * <p>{@code dev_scene worn <page> [bare]} replaces the stands with one page of worn-trim cases ({@link #WORN_PAGES}); bare
 * leaves our trims off, so a pair of shots shows which pixels the trim covers. Offsets below are from the origin; {@code DevSceneCapture} poses its camera on them.
 */
public final class DevSceneCommand {
	/** Cleared area: x -2..23, y 0..5, z 0..7, on a stone floor at y -1. */
	private static final int MIN_X = -2, MAX_X = 23, HEIGHT = 6, MAX_Z = 7;
	/** Stand {@code i} at x 2i, this z. */
	public static final int STANDS_Z = 2;
	/** Frame {@code i} at x FRAMES_X + i, this z, on the floor. */
	public static final int FRAMES_X = 4, FRAMES_Z = 5;
	public static final BlockPos MORTAR = new BlockPos(13, 0, 5);
	public static final BlockPos STATION = new BlockPos(15, 0, 5);
	public static final BlockPos TUNER = new BlockPos(17, 0, 5);

	private record Look(String style, ResourceKey<TrimMaterial> material) {
	}

	/** {@code GalleryClientGameTest}'s looks. */
	private static final List<Look> LOOKS = List.of(
		new Look("slime", TrimMaterials.EMERALD),
		new Look("pulsing", TrimMaterials.GOLD),
		new Look("twinkling", TrimMaterials.LAPIS),
		new Look("magmatic", TrimMaterials.REDSTONE),
		new Look("echoing", TrimMaterials.AMETHYST),
		new Look("gateway", TrimMaterials.DIAMOND),
		new Look("voided", TrimMaterials.DIAMOND));

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final Item[] DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};

	/** The pages of {@code dev_scene worn}, each with its number of wearers, 2 blocks apart along x from 0. */
	public static final List<String> WORN_PAGES = List.of("styles", "gold", "redstone", "lapis", "amethyst", "extras", "drawn");

	public static int wornCount(String page) {
		return switch (page) {
			case "styles" -> 4;
			case "extras" -> 5;
			case "drawn" -> 2;
			default -> 6;
		};
	}

	private DevSceneCommand() {
	}

	static LiteralArgumentBuilder<CommandSourceStack> node() {
		return Commands.literal("dev_scene").requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> build(c.getSource(), false))
			.then(Commands.literal("shaders").executes(c -> build(c.getSource(), true)))
			.then(Commands.literal("worn").then(Commands.argument("page", StringArgumentType.word())
				.executes(c -> worn(c.getSource(), StringArgumentType.getString(c, "page"), false))
				.then(Commands.literal("bare").executes(c -> worn(c.getSource(), StringArgumentType.getString(c, "page"), true)))));
	}

	private static int build(CommandSourceStack source, boolean shaders) {
		ServerLevel level = source.getLevel();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area, e -> e instanceof ArmorStand || e instanceof ItemFrame).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X, HEIGHT - 1, MAX_Z))) {
			level.setBlock(pos, (pos.getY() < origin.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		for (int i = 0; i < 2 + LOOKS.size(); i++) {
			ArmorStand stand = new ArmorStand(level, origin.getX() + 2 * i + 0.5, origin.getY(), origin.getZ() + STANDS_Z + 0.5);
			stand.setNoGravity(true);
			for (int s = 0; s < SLOTS.length; s++) {
				ItemStack armor = new ItemStack(DIAMOND[s]);
				if (i == 1) {
					ArmorTrim.setTrim(level.registryAccess(), armor, new ArmorTrim(
						level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.IRON), silence));
				} else if (i > 1) {
					Look look = LOOKS.get(i - 2);
					TrimsGaloreComponents.TRIM.set(armor, new TrimsGaloreTrim(silence,
						new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look))));
				}
				stand.setItemSlot(SLOTS[s], armor);
			}
			level.addFreshEntity(stand);
		}
		if (shaders) {
			addShaderStands(level, origin, silence);
		}
		for (int i = 0; i < 1 + LOOKS.size(); i++) {
			ItemStack dust = new ItemStack(TrimsGaloreItems.TRIMMING_DUST.get());
			if (i > 0) {
				Look look = LOOKS.get(i - 1);
				TrimsGaloreComponents.DUST.set(dust, DustComposition.of(look.material()));
				TrimsGaloreComponents.STYLE.set(dust, new TrimStyleComponent(Optional.of(style(level, look)), false));
			}
			ItemFrame frame = new ItemFrame(level, origin.offset(FRAMES_X + i, 0, FRAMES_Z), Direction.UP);
			frame.setItem(dust, false);
			level.addFreshEntity(frame);
		}
		level.setBlock(origin.offset(MORTAR), Mortars.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(origin.offset(STATION), TrimmingStations.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(origin.offset(TUNER), DustTuners.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
		CommandSourceStack quiet = source.withSuppressedOutput();
		source.getServer().getCommands().performPrefixedCommand(quiet, "time set 6000");
		source.getServer().getCommands().performPrefixedCommand(quiet, "weather clear");
		// The station and tuner are knowledge-gated; the scene opens both.
		if (source.getPlayer() != null) {
			Knowledge.setLevel(source.getPlayer(), 100);
		}
		source.sendSuccess(() -> Component.literal("Built the dev scene"), false);
		return 1;
	}

	private static int worn(CommandSourceStack source, String page, boolean bare) {
		ServerLevel level = source.getLevel();
		BlockPos origin = BlockPos.containing(source.getPosition());
		AABB area = new AABB(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X + 1, HEIGHT + 1, MAX_Z + 1));
		level.getEntitiesOfClass(Entity.class, area, e -> e instanceof ArmorStand || e instanceof Zombie).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(origin.offset(MIN_X, -1, 0), origin.offset(MAX_X, HEIGHT - 1, MAX_Z))) {
			level.setBlock(pos, (pos.getY() < origin.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		List<Map<EquipmentSlot, ItemStack>> outfits = outfits(level, page, bare);
		for (int i = 0; i < outfits.size(); i++) {
			double x = origin.getX() + 2 * i + 0.5, z = origin.getZ() + STANDS_Z + 0.5;
			boolean zombie = page.equals("extras") && i == outfits.size() - 1;
			LivingEntity wearer = zombie ? new Zombie(level) : new ArmorStand(level, x, origin.getY(), z);
			if (wearer instanceof Zombie still) {
				still.setNoAi(true);
				still.setSilent(true);
			} else {
				wearer.setNoGravity(true);
			}
			// A new living entity faces a random few degrees off south: every run must show the same pose.
			wearer.moveTo(x, origin.getY(), z, 0, 0);
			wearer.setYBodyRot(0);
			wearer.setYHeadRot(0);
			outfits.get(i).forEach(wearer::setItemSlot);
			level.addFreshEntity(wearer);
		}
		source.sendSuccess(() -> Component.literal("Built the worn page " + page), false);
		return 1;
	}

	private static List<Map<EquipmentSlot, ItemStack>> outfits(ServerLevel level, String page, boolean bare) {
		Holder<TrimPattern> silence = level.registryAccess().lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.SILENCE);
		List<Map<EquipmentSlot, ItemStack>> outfits = new ArrayList<>();
		Item[] leather = {Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS};
		Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
		switch (page) {
			case "styles" -> {
				for (Look look : List.of(new Look("pulsing", TrimMaterials.GOLD), new Look("magmatic", TrimMaterials.REDSTONE),
					new Look("slime", TrimMaterials.EMERALD), new Look("gateway", TrimMaterials.DIAMOND))) {
					outfits.add(outfit(DIAMOND, bare ? null : new TrimsGaloreTrim(silence,
						new PaletteSource.Blend(DustComposition.of(look.material())), Optional.of(style(level, look)))));
				}
			}
			case "extras" -> {
				Map<EquipmentSlot, ItemStack> leggings = outfit(DIAMOND, bare ? null : plain(silence, TrimMaterials.GOLD));
				leggings.keySet().retainAll(List.of(EquipmentSlot.LEGS));
				outfits.add(leggings);
				Map<EquipmentSlot, ItemStack> dyed = outfit(leather, bare ? null : plain(silence, TrimMaterials.REDSTONE));
				dyed.values().forEach(armor -> ((DyeableLeatherItem) armor.getItem()).setColor(armor, 0x3C44AA));
				outfits.add(dyed);
				Map<EquipmentSlot, ItemStack> enchanted = outfit(DIAMOND, bare ? null : plain(silence, TrimMaterials.GOLD));
				enchanted.values().forEach(armor -> armor.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 1));
				outfits.add(enchanted);
				ItemStack turtle = new ItemStack(Items.TURTLE_HELMET);
				if (!bare) {
					TrimsGaloreComponents.TRIM.set(turtle, plain(silence, TrimMaterials.AMETHYST));
				}
				outfits.add(new EnumMap<>(Map.of(EquipmentSlot.HEAD, turtle)));
				outfits.add(outfit(iron, bare ? null : plain(silence, TrimMaterials.LAPIS)));
			}
			case "drawn" -> {
				TrimsGaloreTrim drawn = new TrimsGaloreTrim(new PatternSource.Design(drawnDesign()),
					new PaletteSource.Colors(TrimPalette.of(0xFFFFE0FF, 0xFFFF80E0, 0xFFE040C0, 0xFFB020A0, 0xFF801880,
						0xFF601060, 0xFF400840, 0xFF200420)), Optional.empty(), false);
				outfits.add(outfit(DIAMOND, bare ? null : drawn));
				outfits.add(outfit(iron, bare ? null : drawn));
			}
			default -> {
				ResourceKey<TrimMaterial> material = Map.of("gold", TrimMaterials.GOLD, "redstone", TrimMaterials.REDSTONE,
					"lapis", TrimMaterials.LAPIS, "amethyst", TrimMaterials.AMETHYST).get(page);
				Item[] chainmail = {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS};
				Item[] golden = {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
				Item[] netherite = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
				for (Item[] armor : List.of(leather, chainmail, iron, golden, DIAMOND, netherite)) {
					outfits.add(outfit(armor, bare ? null : plain(silence, material)));
				}
			}
		}
		return outfits;
	}

	/** The four pieces of {@code armor}, each with {@code trim} (null = none). */
	private static Map<EquipmentSlot, ItemStack> outfit(Item[] armor, TrimsGaloreTrim trim) {
		Map<EquipmentSlot, ItemStack> outfit = new EnumMap<>(EquipmentSlot.class);
		for (int s = 0; s < SLOTS.length; s++) {
			ItemStack stack = new ItemStack(armor[s]);
			if (trim != null) {
				TrimsGaloreComponents.TRIM.set(stack, trim);
			}
			outfit.put(SLOTS[s], stack);
		}
		return outfit;
	}

	private static TrimsGaloreTrim plain(Holder<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
		return new TrimsGaloreTrim(pattern, new PaletteSource.Blend(DustComposition.of(material)), Optional.empty());
	}

	/** A cross on the chest, a band on the helmet and stripes on boots and leggings (armor texture cells). */
	private static TrimDesign drawnDesign() {
		Cells body = Cells.empty();
		Cells legs = Cells.empty();
		for (int i = 0; i < 8; i++) {
			body = body.with(20 + i, 21 + i, Cells.DRAWN).with(27 - i, 21 + i, Cells.DRAWN).with(8 + i, 11, Cells.DRAWN);
		}
		for (int y = 20; y < 32; y++) {
			body = body.with(5, y, Cells.DRAWN);
			legs = legs.with(6, y, Cells.DRAWN);
		}
		return new TrimDesign(Optional.of("scene"), body, legs);
	}

	private static Holder<TrimStyle> style(ServerLevel level, Look look) {
		return style(level, look.style());
	}

	private static Holder<TrimStyle> style(ServerLevel level, String id) {
		return level.registryAccess().lookupOrThrow(TrimStyle.KEY).getOrThrow(ResourceKey.create(TrimStyle.KEY, TrimsGalore.id(id)));
	}

	/** {@code ShaderGlowClientGameTest}'s glow, voided_gem and voided_armor_anchor looks, on diamond armor. */
	private static void addShaderStands(ServerLevel level, BlockPos origin, Holder<TrimPattern> silence) {
		PaletteSource gold = new PaletteSource.Blend(DustComposition.of(TrimMaterials.GOLD));
		StyleParams anchor = new StyleParams(new TreeMap<>(Map.of("anchor", new StyleParams.Value.Text("armor"))));
		Holder<TrimStyle> voided = style(level, "voided");
		TrimStyle.GemDust gem = voided.value().gemDust().orElseThrow();
		TrimsGaloreTrim[] trims = {
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), gold, Optional.empty(), true, Optional.empty()),
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), new PaletteSource.Colors(gem.palette()), Optional.of(voided), false, gem.params()),
			new TrimsGaloreTrim(new PatternSource.Vanilla(silence), gold, Optional.of(voided), false, Optional.of(anchor))};
		for (int i = 0; i < trims.length; i++) {
			ArmorStand stand = new ArmorStand(level, origin.getX() + 18.5 + 2 * i, origin.getY(), origin.getZ() + STANDS_Z + 0.5);
			stand.setNoGravity(true);
			for (int s = 0; s < SLOTS.length; s++) {
				ItemStack armor = new ItemStack(DIAMOND[s]);
				TrimsGaloreComponents.TRIM.set(armor, trims[i]);
				stand.setItemSlot(SLOTS[s], armor);
			}
			level.addFreshEntity(stand);
		}
	}
}
