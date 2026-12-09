package com.akf.garden.data;

import com.akf.garden.core.appearance.BreedingCondition;
import com.akf.garden.core.appearance.VarietyCondition;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.appearance.VarietyPattern;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 名前付き品種（設計書 4.8・9.2）。データパック {@code data/<名前空間>/ak_garden/variety/*.json} からサーバーが読み、
 * つないでいる人に送る（{@link com.akf.garden.network.VarietiesS2C}）。サーバーでもクライアントでも、ここに入っている表を使う。
 */
public final class NamedVarieties {
	/**
	 * 名前付き品種1つ。
	 *
	 * @param id      ID（ファイルの場所）
	 * @param pattern 見た目の型
	 * @param name    名前
	 * @param order     図鑑に並べる順
	 * @param condition 特別な条件（設計書 4.4.3。無ければ {@link VarietyCondition#NONE}）
	 * @param growth    育ての条件（設計書 4.4.3。無ければ {@link BreedingCondition#NONE}）
	 */
	public record Named(Identifier id, VarietyPattern pattern, Component name, int order, VarietyCondition condition,
			BreedingCondition growth) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Named> STREAM_CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, Named::id,
				ByteBufCodecs.STRING_UTF8.map(VarietyPattern::parse, VarietyPattern::toString), Named::pattern,
				ComponentSerialization.STREAM_CODEC, Named::name,
				ByteBufCodecs.VAR_INT, Named::order,
				ByteBufCodecs.fromCodecTrusted(CONDITION_CODEC), Named::condition,
				ByteBufCodecs.fromCodecTrusted(GROWTH_CODEC), Named::growth,
				Named::new);

		public Named {
			if (condition == null) condition = VarietyCondition.NONE;
			if (growth == null) growth = BreedingCondition.NONE;
		}
	}

	/** 育ての条件の保存の形（設計書 9.2。{@code condition} の中に特別な条件と一緒に書く）。 */
	public static final MapCodec<BreedingCondition> GROWTH_MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.intRange(0, 8).optionalFieldOf("lineages", 0).forGetter(BreedingCondition::lineages),
			Codec.intRange(0, 1000).optionalFieldOf("generation", 0).forGetter(BreedingCondition::generation),
			Codec.BOOL.optionalFieldOf("pure", false).forGetter(BreedingCondition::pure)
	).apply(i, BreedingCondition::new));

	public static final Codec<BreedingCondition> GROWTH_CODEC = GROWTH_MAP_CODEC.codec();

	/** {@code condition} の中身：特別な条件と育ての条件。 */
	public record Conditions(VarietyCondition special, BreedingCondition growth) {
		public static final Conditions NONE = new Conditions(VarietyCondition.NONE, BreedingCondition.NONE);

		public static final Codec<Conditions> CODEC = RecordCodecBuilder.create(i -> i.group(
				CONDITION_MAP_CODEC.forGetter(Conditions::special),
				GROWTH_MAP_CODEC.forGetter(Conditions::growth)
		).apply(i, Conditions::new));
	}

	/** 特別な条件の保存の形（設計書 9.2）。 */
	public static final MapCodec<VarietyCondition> CONDITION_MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.STRING.validate(s -> s.equals("night") || s.equals("day") ? DataResult.success(s) : DataResult.error(() -> "time must be night or day"))
					.optionalFieldOf("time").forGetter(c -> Optional.ofNullable(c.time())),
			Codec.BOOL.optionalFieldOf("full_moon", false).forGetter(VarietyCondition::fullMoon),
			Codec.BOOL.optionalFieldOf("rain", false).forGetter(VarietyCondition::rain),
			Codec.BOOL.optionalFieldOf("snowy", false).forGetter(VarietyCondition::snowy),
			Codec.BOOL.optionalFieldOf("greenhouse", false).forGetter(VarietyCondition::greenhouse),
			Codec.STRING.optionalFieldOf("biome").forGetter(c -> Optional.ofNullable(c.biome()))
	).apply(i, (time, moon, rain, snowy, greenhouse, biome) -> new VarietyCondition(time.orElse(null), moon, rain, snowy, greenhouse,
			biome.orElse(null))));

	public static final Codec<VarietyCondition> CONDITION_CODEC = CONDITION_MAP_CODEC.codec();

	/** データパックの1ファイル。 */
	public record Definition(VarietyPattern key, Component name, int order, Conditions condition) {
		public static final Codec<VarietyPattern> PATTERN_CODEC = Codec.STRING.comapFlatMap(s -> {
			VarietyPattern p = VarietyPattern.parse(s);
			return p != null ? DataResult.success(p) : DataResult.error(() -> "Bad variety key: " + s);
		}, VarietyPattern::toString);

		public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
				PATTERN_CODEC.fieldOf("key").forGetter(Definition::key),
				ComponentSerialization.CODEC.fieldOf("name").forGetter(Definition::name),
				Codec.INT.optionalFieldOf("order", 1000).forGetter(Definition::order),
				Conditions.CODEC.optionalFieldOf("condition", Conditions.NONE).forGetter(Definition::condition)
		).apply(i, Definition::new));
	}

	private static volatile List<Named> all = List.of();

	private NamedVarieties() {
	}

	/** 読んだ表に入れ替える（並べる順：{@code order}、同じなら ID）。 */
	public static void replace(List<Named> loaded) {
		List<Named> list = new ArrayList<>(loaded);
		list.sort(Comparator.comparingInt(Named::order).thenComparing(n -> n.id().toString()));
		all = List.copyOf(list);
	}

	public static List<Named> all() {
		return all;
	}

	/** その系統の名前付き品種（図鑑に並べる順）。 */
	public static List<Named> ofStrain(String strain) {
		List<Named> out = new ArrayList<>();
		for (Named n : all) if (n.pattern().strain().equals(strain)) out.add(n);
		return out;
	}

	/** その見た目に当てはまる名前付き品種すべて。 */
	public static List<Named> matching(VarietyKey key) {
		List<Named> out = new ArrayList<>();
		for (Named n : all) if (n.pattern().matches(key)) out.add(n);
		return out;
	}

	/** 名前として出す1つ：決まっている部分の多いもの（同じなら表の前の方）。無ければ {@code null}。 */
	public static Named nameFor(VarietyKey key) {
		Named best = null;
		for (Named n : all) {
			if (n.pattern().matches(key) && (best == null || n.pattern().specificity() > best.pattern().specificity())) best = n;
		}
		return best;
	}

	public static Named byId(Identifier id) {
		for (Named n : all) if (n.id().equals(id)) return n;
		return null;
	}
}
