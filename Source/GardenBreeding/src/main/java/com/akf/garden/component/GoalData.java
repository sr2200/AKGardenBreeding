package com.akf.garden.component;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.goal.Goal;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * データコンポーネント {@code ak_garden:goal}（目標の札、設計書 4.9・5.2.1）の保存の形。書いていない項目は省く。
 *
 * <pre>
 * { "color": "red", "depth": "deep", "form": "double", "size": "large", "pattern": "plain", "strengthen": ["cold"] }
 * </pre>
 * 名前は見た目のキー（設計書 5.2.3）と同じ。強めたい適応は {@link Adaptation#id()}。
 */
public final class GoalData {
	private static final Codec<String> COLOR = Codec.STRING.validate(s -> s.matches("[a-z0-9_]+")
			? DataResult.success(s) : DataResult.error(() -> "Bad color name: " + s));
	private static final Codec<Depth> DEPTH = named(Depth::byId, Depth::id);
	private static final Codec<Form> FORM = named(Form::byId, Form::id);
	private static final Codec<Size> SIZE = named(Size::byId, Size::id);
	private static final Codec<Pattern> PATTERN = named(Pattern::byId, Pattern::id);
	private static final Codec<Adaptation> ADAPTATION = named(Adaptation::byId, Adaptation::id);

	public static final Codec<Goal> CODEC = RecordCodecBuilder.create(i -> i.group(
			COLOR.optionalFieldOf("color").forGetter(g -> Optional.ofNullable(g.color())),
			DEPTH.optionalFieldOf("depth").forGetter(g -> Optional.ofNullable(g.depth())),
			FORM.optionalFieldOf("form").forGetter(g -> Optional.ofNullable(g.form())),
			SIZE.optionalFieldOf("size").forGetter(g -> Optional.ofNullable(g.size())),
			PATTERN.optionalFieldOf("pattern").forGetter(g -> Optional.ofNullable(g.pattern())),
			ADAPTATION.listOf().optionalFieldOf("strengthen", List.of()).forGetter(Goal::strengthenInOrder)
	).apply(i, (color, depth, form, size, pattern, strengthen) -> new Goal(color.orElse(null), depth.orElse(null), form.orElse(null),
			size.orElse(null), pattern.orElse(null), strengthen.isEmpty() ? EnumSet.noneOf(Adaptation.class) : EnumSet.copyOf(strengthen))));

	public static final StreamCodec<ByteBuf, Goal> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

	private GoalData() {
	}

	private static <T> Codec<T> named(Function<String, T> byId, Function<T, String> id) {
		return Codec.STRING.comapFlatMap(s -> {
			T value = byId.apply(s);
			return value != null ? DataResult.success(value) : DataResult.error(() -> "Unknown name: " + s);
		}, id);
	}
}
