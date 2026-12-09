package com.akf.garden.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 花粉（設計書 5.5）：受粉の筆のデータコンポーネント {@code ak_garden:pollen} と、受粉した花のブロックエンティティ（父の情報）が持つ。
 *
 * @param strain 父の系統（違う系統どうしは掛け合わせられない）
 * @param father 父の遺伝子（株の番号と先祖も。子の先祖の記録に使う）
 */
public record PollenData(String strain, GenomeData father) {
	public static final Codec<PollenData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("strain").forGetter(PollenData::strain),
			GenomeData.CODEC.fieldOf("father").forGetter(PollenData::father)
	).apply(i, PollenData::new));

	public static final StreamCodec<ByteBuf, PollenData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

	public PollenData {
		if (strain == null || father == null) throw new IllegalArgumentException("strain and father are required");
	}
}
