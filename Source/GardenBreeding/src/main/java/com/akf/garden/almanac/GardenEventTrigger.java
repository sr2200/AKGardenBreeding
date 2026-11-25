package com.akf.garden.almanac;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Optional;

/**
 * 進捗の条件 {@code ak_garden:garden_event}（設計書 6.2）：庭の出来事1つにつき1つの条件。サーバーが出来事の名前と数を知らせ、
 * 名前が同じで数が {@code min} 以上なら達成。
 * <pre>{"trigger": "ak_garden:garden_event", "conditions": {"event": "named", "min": 10}}</pre>
 */
public final class GardenEventTrigger extends SimpleCriterionTrigger<GardenEventTrigger.Instance> {
	@Override
	public Codec<Instance> codec() {
		return Instance.CODEC;
	}

	public void trigger(ServerPlayer player, String event, long value) {
		trigger(player, instance -> instance.event().equals(event) && value >= instance.min());
	}

	public record Instance(Optional<Holder<LootItemCondition>> player, String event, long min) implements SimpleCriterionTrigger.SimpleInstance {
		public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
				LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
				Codec.STRING.fieldOf("event").forGetter(Instance::event),
				Codec.LONG.optionalFieldOf("min", 0L).forGetter(Instance::min)
		).apply(i, Instance::new));
	}
}
