package com.akf.garden.component;

import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.show.BouquetScoring;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

/**
 * 花束・花冠に入れた花の並び（データコンポーネント {@code ak_garden:bouquet}、設計書 5.10）。切り花と同じく、遺伝子は持たない。
 *
 * @param flowers 花（1本ずつ見た目のキーと登録番号）。作業台の左上からの順
 */
public record BouquetData(List<Flower> flowers) {
	/**
	 * 花1本。
	 *
	 * @param variety    見た目のキー（{@link VarietyKey} の文字）
	 * @param registered 登録番号（登録品種でなければ 0）
	 */
	public record Flower(String variety, int registered) {
		public static final Codec<Flower> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.validate(s -> VarietyKey.parse(s) != null ? DataResult.success(s) : DataResult.error(() -> "Bad variety key: " + s))
						.fieldOf("variety").forGetter(Flower::variety),
				Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("registered", 0).forGetter(Flower::registered)
		).apply(i, Flower::new));

		public VarietyKey key() {
			return VarietyKey.parse(variety);
		}
	}

	public static final Codec<BouquetData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.list(Flower.CODEC, 1, BouquetScoring.MAX_FLOWERS).fieldOf("flowers").forGetter(BouquetData::flowers)
	).apply(i, BouquetData::new));

	public static final StreamCodec<ByteBuf, BouquetData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

	public BouquetData {
		flowers = List.copyOf(flowers);
	}
}
