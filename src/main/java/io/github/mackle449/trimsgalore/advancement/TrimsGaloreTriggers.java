package io.github.mackle449.trimsgalore.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.trim.PaletteSource;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreComponents;
import io.github.mackle449.trimsgalore.trim.TrimsGaloreTrim;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * The mod's own advancement criterion triggers (data-driven: advancement JSON names them by id, no mixins). Each fires
 * from the server code path of the action it names; {@code trigger} only evaluates the advancements a player still
 * lacks, so firing is cheap.
 * <ul>
 * <li>{@code trimsgalore:grind_dust}: a mortar grind gave dust; conditions {@code styles} (any of; empty = any),
 * {@code glow}, {@code special}.</li>
 * <li>{@code trimsgalore:journal_save}: a dust or design was saved in the journal; condition
 * {@code kind} ({@code dust} | {@code design}).</li>
 * <li>{@code trimsgalore:write_design}: a design was written at the Trimming Station.</li>
 * <li>{@code trimsgalore:grind_trim}: a trimmed piece was ground at a grindstone for shards.</li>
 * <li>{@code trimsgalore:tune_dust}: the Dust Tuner made ({@code craft}) or retuned ({@code modify}) dust.</li>
 * <li>{@code trimsgalore:knowledge_count}: the knowledge count changed or was scanned; condition {@code min}.</li>
 * <li>{@code trimsgalore:special_set}: all four armor slots hold a trim with special dust of one style; condition
 * {@code style} (checked every {@link #SET_CHECK_INTERVAL} ticks, no equipment event exists).</li>
 * </ul>
 */
public final class TrimsGaloreTriggers {
	/** Ticks between worn-set checks per player. */
	public static final int SET_CHECK_INTERVAL = 10;
	private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

	public static final GrindDust GRIND_DUST = register("grind_dust", new GrindDust());
	public static final JournalSave JOURNAL_SAVE = register("journal_save", new JournalSave());
	public static final Action WRITE_DESIGN = register("write_design", new Action());
	public static final Action GRIND_TRIM = register("grind_trim", new Action());
	public static final TuneDust TUNE_DUST = register("tune_dust", new TuneDust());
	public static final KnowledgeCount KNOWLEDGE_COUNT = register("knowledge_count", new KnowledgeCount());
	public static final SpecialSet SPECIAL_SET = register("special_set", new SpecialSet());

	private TrimsGaloreTriggers() {
	}

	private static <T extends SimpleCriterionTrigger<?>> T register(String name, T trigger) {
		return Registry.register(BuiltInRegistries.TRIGGER_TYPES, TrimsGalore.id(name), trigger);
	}

	/** Forces registration and starts the worn-set check. */
	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + player.getId()) % SET_CHECK_INTERVAL == 0) {
					checkSet(player);
				}
			}
		});
	}

	/** Fires {@link #SPECIAL_SET} if the player wears a full special set of one style. */
	public static void checkSet(ServerPlayer player) {
		wornSpecialSet(player).ifPresent(style -> SPECIAL_SET.trigger(player, style));
	}

	/** The style of the special dust trimming all four worn armor pieces, if they share one. */
	public static Optional<Identifier> wornSpecialSet(ServerPlayer player) {
		Identifier shared = null;
		for (EquipmentSlot slot : ARMOR) {
			Optional<Identifier> style = specialStyle(player.getItemBySlot(slot));
			if (style.isEmpty() || shared != null && !shared.equals(style.get())) {
				return Optional.empty();
			}
			shared = style.get();
		}
		return Optional.ofNullable(shared);
	}

	/** The style of the special dust on {@code stack}'s trim (a trim with no palette and a style), if it has one. */
	public static Optional<Identifier> specialStyle(ItemStack stack) {
		TrimsGaloreTrim trim = stack.get(TrimsGaloreComponents.TRIM);
		if (trim == null || !(trim.palette() instanceof PaletteSource.None)) {
			return Optional.empty();
		}
		return trim.style().flatMap(TrimsGaloreTriggers::styleId);
	}

	public static Optional<Identifier> styleId(Holder<TrimStyle> style) {
		return style.unwrapKey().map(ResourceKey::identifier);
	}

	/** A trigger with no conditions beyond the player. */
	public static final class Action extends SimpleCriterionTrigger<Action.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player)
			).apply(i, Instance::new));
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		public void trigger(ServerPlayer player) {
			trigger(player, instance -> true);
		}
	}

	public static final class JournalSave extends SimpleCriterionTrigger<JournalSave.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player, Optional<String> kind) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Codec.STRING.optionalFieldOf("kind").forGetter(Instance::kind)
			).apply(i, Instance::new));
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		/** {@code kind} is {@code dust} or {@code design}. */
		public void trigger(ServerPlayer player, String kind) {
			trigger(player, instance -> instance.kind().map(kind::equals).orElse(true));
		}
	}

	public static final class GrindDust extends SimpleCriterionTrigger<GrindDust.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player, List<Identifier> styles, Optional<Boolean> glow,
			Optional<Boolean> special) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Identifier.CODEC.listOf().optionalFieldOf("styles", List.of()).forGetter(Instance::styles),
				Codec.BOOL.optionalFieldOf("glow").forGetter(Instance::glow),
				Codec.BOOL.optionalFieldOf("special").forGetter(Instance::special)
			).apply(i, Instance::new));

			boolean matches(Optional<Identifier> style, boolean glow, boolean special) {
				return (styles.isEmpty() || style.isPresent() && styles.contains(style.get()))
					&& this.glow.map(g -> g == glow).orElse(true) && this.special.map(s -> s == special).orElse(true);
			}
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		/** A grind gave dust of {@code style} (if any), glowing or not, special (no composition) or not. */
		public void trigger(ServerPlayer player, Optional<Identifier> style, boolean glow, boolean special) {
			trigger(player, instance -> instance.matches(style, glow, special));
		}
	}

	public static final class TuneDust extends SimpleCriterionTrigger<TuneDust.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player, Optional<String> action) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Codec.STRING.optionalFieldOf("action").forGetter(Instance::action)
			).apply(i, Instance::new));
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		/** {@code action} is {@code craft} or {@code modify}. */
		public void trigger(ServerPlayer player, String action) {
			trigger(player, instance -> instance.action().map(action::equals).orElse(true));
		}
	}

	public static final class KnowledgeCount extends SimpleCriterionTrigger<KnowledgeCount.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player, int min) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Codec.INT.optionalFieldOf("min", 0).forGetter(Instance::min)
			).apply(i, Instance::new));
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		public void trigger(ServerPlayer player, int count) {
			trigger(player, instance -> count >= instance.min());
		}
	}

	public static final class SpecialSet extends SimpleCriterionTrigger<SpecialSet.Instance> {
		public record Instance(Optional<Holder<LootItemCondition>> player, Optional<Identifier> style) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Identifier.CODEC.optionalFieldOf("style").forGetter(Instance::style)
			).apply(i, Instance::new));
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		public void trigger(ServerPlayer player, Identifier style) {
			trigger(player, instance -> instance.style().map(style::equals).orElse(true));
		}
	}
}
