package com.akf.garden.component;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * データコンポーネント {@code ak_garden:genome} の中身（設計書 5.2.2）。株・種のアイテムと、品種の花のブロックエンティティが持つ。
 * 新しい項目は省略可能にし、{@code format} で古い版を読み直す。
 *
 * @param format            遺伝子の形の版番号
 * @param genome            染色体2組（保存は {@link GenomeNotation} の文字。変異の印も含む）
 * @param visibleGeneration 見える世代（咲かせた回数）
 * @param totalGeneration   裏を含めた世代
 */
public record GenomeData(int format, Genome genome, int visibleGeneration, int totalGeneration) {
	/** 今の版。 */
	public static final int FORMAT = 1;

	public static final Codec<Genome> GENOME_CODEC = Codec.STRING.comapFlatMap(GenomeData::parse, GenomeNotation::format);

	public static final Codec<GenomeData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("format", FORMAT).forGetter(GenomeData::format),
			GENOME_CODEC.fieldOf("chromosomes").forGetter(GenomeData::genome),
			Codec.INT.optionalFieldOf("visible_generation", 0).forGetter(GenomeData::visibleGeneration),
			Codec.INT.optionalFieldOf("total_generation", 0).forGetter(GenomeData::totalGeneration)
	).apply(i, GenomeData::new));

	public static final StreamCodec<ByteBuf, GenomeData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GenomeData::format,
			ByteBufCodecs.STRING_UTF8.map(GenomeNotation::parseGenome, GenomeNotation::format), GenomeData::genome,
			ByteBufCodecs.VAR_INT, GenomeData::visibleGeneration,
			ByteBufCodecs.VAR_INT, GenomeData::totalGeneration,
			GenomeData::new);

	public GenomeData {
		if (genome == null) throw new IllegalArgumentException("genome is required");
		visibleGeneration = Math.max(0, visibleGeneration);
		totalGeneration = Math.max(visibleGeneration, totalGeneration);
	}

	public static GenomeData of(Genome genome) {
		return new GenomeData(FORMAT, genome, 0, 0);
	}

	private static DataResult<Genome> parse(String text) {
		try {
			return DataResult.success(GenomeNotation.parseGenome(text));
		} catch (IllegalArgumentException e) {
			return DataResult.error(e::getMessage);
		}
	}
}
