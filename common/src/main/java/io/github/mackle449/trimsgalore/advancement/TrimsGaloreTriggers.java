package io.github.mackle449.trimsgalore.advancement;

import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.platform.Registered;
import io.github.mackle449.trimsgalore.platform.Services;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

/**
 * The mod's own advancement criterion triggers (data-driven: advancement JSON names them by id, no mixins). Each fires
 * from the server code path of the action it names; {@code trigger} only evaluates the advancements a player still
 * lacks, so firing is cheap.
 * <ul>
 * <li>{@code trimsgalore:grind_dust}: a mortar grind gave dust; conditions {@code styles} (any of; empty = any),
 * {@code glow}, {@code gem} (the gem recipe made it; the dust itself doesn't say).</li>
 * <li>{@code trimsgalore:journal_save}: a dust or design was saved in the journal; condition
 * {@code kind} ({@code dust} | {@code design}).</li>
 * <li>{@code trimsgalore:write_design}: a design was written at the Trimming Station.</li>
 * <li>{@code trimsgalore:grind_trim}: a trimmed piece was ground at a grindstone for shards.</li>
 * <li>{@code trimsgalore:tune_dust}: the Dust Tuner made ({@code craft}) or retuned ({@code modify}) dust.</li>
 * <li>{@code trimsgalore:knowledge_count}: the knowledge count changed or was scanned; condition {@code min}.</li>
 * </ul>
 */
public final class TrimsGaloreTriggers {
	public static final Registered<GrindDust> GRIND_DUST = register("grind_dust", GrindDust::new);
	public static final Registered<JournalSave> JOURNAL_SAVE = register("journal_save", JournalSave::new);
	public static final Registered<Action> WRITE_DESIGN = register("write_design", Action::new);
	public static final Registered<Action> GRIND_TRIM = register("grind_trim", Action::new);
	public static final Registered<TuneDust> TUNE_DUST = register("tune_dust", TuneDust::new);
	public static final Registered<KnowledgeCount> KNOWLEDGE_COUNT = register("knowledge_count", KnowledgeCount::new);

	private TrimsGaloreTriggers() {
	}

	private static <T extends SimpleCriterionTrigger<?>> Registered<T> register(String name, Supplier<T> trigger) {
		return Services.REGISTRATION.register(Registries.TRIGGER_TYPE, TrimsGalore.id(name), trigger);
	}

	/** Forces registration. */
	public static void register() {
	}

	public static Optional<ResourceLocation> styleId(Holder<TrimStyle> style) {
		return style.unwrapKey().map(ResourceKey::location);
	}

	/** A trigger with no conditions beyond the player. */
	public static final class Action extends SimpleCriterionTrigger<Action.Instance> {
		public record Instance(Optional<ContextAwarePredicate> player) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player)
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
		public record Instance(Optional<ContextAwarePredicate> player, Optional<String> kind) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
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
		public record Instance(Optional<ContextAwarePredicate> player, List<ResourceLocation> styles, Optional<Boolean> glow,
			Optional<Boolean> gem) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
				ResourceLocation.CODEC.listOf().optionalFieldOf("styles", List.of()).forGetter(Instance::styles),
				Codec.BOOL.optionalFieldOf("glow").forGetter(Instance::glow),
				Codec.BOOL.optionalFieldOf("gem").forGetter(Instance::gem)
			).apply(i, Instance::new));

			boolean matches(Optional<ResourceLocation> style, boolean glow, boolean gem) {
				return (styles.isEmpty() || style.isPresent() && styles.contains(style.get()))
					&& this.glow.map(g -> g == glow).orElse(true) && this.gem.map(g -> g == gem).orElse(true);
			}
		}

		@Override
		public Codec<Instance> codec() {
			return Instance.CODEC;
		}

		/** A grind gave dust of {@code style} (if any), glowing or not, by the gem recipe or not. */
		public void trigger(ServerPlayer player, Optional<ResourceLocation> style, boolean glow, boolean gem) {
			trigger(player, instance -> instance.matches(style, glow, gem));
		}
	}

	public static final class TuneDust extends SimpleCriterionTrigger<TuneDust.Instance> {
		public record Instance(Optional<ContextAwarePredicate> player, Optional<String> action) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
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
		public record Instance(Optional<ContextAwarePredicate> player, int min) implements SimpleCriterionTrigger.SimpleInstance {
			static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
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
}
