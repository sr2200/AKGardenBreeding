package com.akf.garden.component;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * データコンポーネント {@code ak_garden:genome} の中身（設計書 5.2.2）。株・種のアイテムと、品種の花のブロックエンティティが持つ。
 * 新しい項目は省略可能にし、{@code format} で古い版を読み直す。
 *
 * @param format            遺伝子の形の版番号
 * @param genome            染色体2組（保存は {@link GenomeNotation} の文字。変異の印も含む）
 * @param visibleGeneration 見える世代（咲かせた回数）
 * @param totalGeneration   裏を含めた世代
 * @param plantId           株の番号。種には無く（0）、植えた時に付く。株分けした株は同じ番号を受け継ぐ
 * @param ancestors         親と祖父母（2代前まで）。野生の花から取った株は無い
 */
public record GenomeData(int format, Genome genome, int visibleGeneration, int totalGeneration, long plantId, Ancestors ancestors) {
	/** 今の版。 */
	public static final int FORMAT = 1;

	public static final Codec<Genome> GENOME_CODEC = Codec.STRING.comapFlatMap(GenomeData::parse, GenomeNotation::format);

	public static final Codec<Ancestor> ANCESTOR_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("plant_id", 0L).forGetter(Ancestor::plantId),
			Codec.STRING.fieldOf("variety").forGetter(Ancestor::variety),
			Codec.BOOL.optionalFieldOf("sport", false).forGetter(Ancestor::sport)
	).apply(i, Ancestor::new));

	public static final Codec<Ancestors> ANCESTORS_CODEC = RecordCodecBuilder.create(i -> i.group(
			ancestor("father", Ancestors::father),
			ancestor("mother", Ancestors::mother),
			ancestor("father_father", Ancestors::fatherFather),
			ancestor("father_mother", Ancestors::fatherMother),
			ancestor("mother_father", Ancestors::motherFather),
			ancestor("mother_mother", Ancestors::motherMother)
	).apply(i, (f, m, ff, fm, mf, mm) -> new Ancestors(f.orElse(null), m.orElse(null),
			ff.orElse(null), fm.orElse(null), mf.orElse(null), mm.orElse(null))));

	public static final Codec<GenomeData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("format", FORMAT).forGetter(GenomeData::format),
			GENOME_CODEC.fieldOf("chromosomes").forGetter(GenomeData::genome),
			Codec.INT.optionalFieldOf("visible_generation", 0).forGetter(GenomeData::visibleGeneration),
			Codec.INT.optionalFieldOf("total_generation", 0).forGetter(GenomeData::totalGeneration),
			Codec.LONG.optionalFieldOf("plant_id", 0L).forGetter(GenomeData::plantId),
			ANCESTORS_CODEC.optionalFieldOf("ancestors", Ancestors.NONE).forGetter(GenomeData::ancestors)
	).apply(i, GenomeData::new));

	public static final StreamCodec<ByteBuf, GenomeData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

	public GenomeData {
		if (genome == null) throw new IllegalArgumentException("genome is required");
		visibleGeneration = Math.max(0, visibleGeneration);
		totalGeneration = Math.max(visibleGeneration, totalGeneration);
		if (ancestors == null) ancestors = Ancestors.NONE;
	}

	public GenomeData(int format, Genome genome, int visibleGeneration, int totalGeneration) {
		this(format, genome, visibleGeneration, totalGeneration, 0L, Ancestors.NONE);
	}

	public static GenomeData of(Genome genome) {
		return new GenomeData(FORMAT, genome, 0, 0);
	}

	public boolean hasPlantId() {
		return plantId != 0L;
	}

	public GenomeData withPlantId(long id) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, id, ancestors);
	}

	/** 種にする時：株の番号を外す（親が同じで遺伝子も同じ種が重なるように）。 */
	public GenomeData withoutPlantId() {
		return withPlantId(0L);
	}

	private static MapCodec<Optional<Ancestor>> ancestorField(String name) {
		return ANCESTOR_CODEC.optionalFieldOf(name);
	}

	private static <O> RecordCodecBuilder<O, Optional<Ancestor>> ancestor(String name, java.util.function.Function<O, Ancestor> getter) {
		return ancestorField(name).forGetter(o -> Optional.ofNullable(getter.apply(o)));
	}

	private static DataResult<Genome> parse(String text) {
		try {
			return DataResult.success(GenomeNotation.parseGenome(text));
		} catch (IllegalArgumentException e) {
			return DataResult.error(e::getMessage);
		}
	}
}
