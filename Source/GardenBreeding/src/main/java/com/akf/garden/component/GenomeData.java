package com.akf.garden.component;

import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Kinship;
import com.akf.garden.core.kinship.Lineage;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.NbtAccounter;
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
 * @param inbreeding        近交（0〜100、設計書 4.7）
 * @param lineage           家系の印と割合（設計書 4.7.3）
 * @param landStreak        同じバイオームで続いた世代（設計書 4.5.5）。母が咲いていた所で決まる。無ければ {@code null}
 * @param lastBloom         最後に咲いた時の記録（設計書 4.5.4）。株だけが持つ。無ければ {@code null}
 * @param hiddenGenerations この株（種）ができるまでに裏で進んだ世代の数（設計書 4.6.2）
 * @param registered        登録番号（設計書 4.8.1）。0 は登録品種でない
 */
public record GenomeData(int format, Genome genome, int visibleGeneration, int totalGeneration, long plantId, Ancestors ancestors,
						 int inbreeding, Lineage lineage, LandStreak landStreak, LastBloom lastBloom,
						 int hiddenGenerations, int registered) {
	/** 今の版。段階4で足した項目（{@code inbreeding} など）は省略可能なので、版は上げない。 */
	public static final int FORMAT = 1;
	/** 版番号の無い genome の版（0.0.41 までは、版番号が既定と同じ 1 なので書かれていなかった）。版を上げても変えない。 */
	public static final int FORMAT_WITHOUT_FIELD = 1;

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

	public static final Codec<Lineage.Entry> LINEAGE_ENTRY_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.fieldOf("id").forGetter(Lineage.Entry::id),
			Codec.STRING.optionalFieldOf("biome", "").forGetter(Lineage.Entry::biome),
			Codec.DOUBLE.fieldOf("share").forGetter(Lineage.Entry::share),
			Codec.STRING.optionalFieldOf("wild", "").forGetter(Lineage.Entry::wild)
	).apply(i, Lineage.Entry::new));

	public static final Codec<Lineage> LINEAGE_CODEC = LINEAGE_ENTRY_CODEC.listOf().xmap(Lineage::new, Lineage::entries);

	public static final Codec<LandStreak> LAND_STREAK_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("biome").forGetter(LandStreak::biome),
			Codec.INT.optionalFieldOf("visible", 0).forGetter(LandStreak::visible),
			Codec.INT.optionalFieldOf("total", 0).forGetter(LandStreak::total)
	).apply(i, LandStreak::new));

	public static final Codec<LastBloom> LAST_BLOOM_CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("biome").forGetter(LastBloom::biome),
			Codec.INT.optionalFieldOf("fitness", 0).forGetter(LastBloom::fitness),
			LAND_STREAK_CODEC.optionalFieldOf("streak").forGetter(b -> Optional.of(b.streak()))
	).apply(i, (biome, fitness, streak) -> new LastBloom(biome, fitness, streak.orElse(null))));

	public static final Codec<GenomeData> CODEC = RecordCodecBuilder.create(i -> i.group(
			// 既定の値つきの optionalFieldOf は既定と同じ値を書かないので、版番号はいつも書く。無い時は 1（版番号を書いていなかった頃の形）
			Codec.INT.optionalFieldOf("format").xmap(f -> f.orElse(FORMAT_WITHOUT_FIELD), Optional::of).forGetter(GenomeData::format),
			GENOME_CODEC.fieldOf("chromosomes").forGetter(GenomeData::genome),
			Codec.INT.optionalFieldOf("visible_generation", 0).forGetter(GenomeData::visibleGeneration),
			Codec.INT.optionalFieldOf("total_generation", 0).forGetter(GenomeData::totalGeneration),
			Codec.LONG.optionalFieldOf("plant_id", 0L).forGetter(GenomeData::plantId),
			ANCESTORS_CODEC.optionalFieldOf("ancestors", Ancestors.NONE).forGetter(GenomeData::ancestors),
			Codec.INT.optionalFieldOf("inbreeding", 0).forGetter(GenomeData::inbreeding),
			LINEAGE_CODEC.optionalFieldOf("lineage", Lineage.NONE).forGetter(GenomeData::lineage),
			LAND_STREAK_CODEC.optionalFieldOf("land_streak").forGetter(g -> Optional.ofNullable(g.landStreak())),
			LAST_BLOOM_CODEC.optionalFieldOf("last_bloom").forGetter(g -> Optional.ofNullable(g.lastBloom())),
			Codec.INT.optionalFieldOf("hidden_generations", 0).forGetter(GenomeData::hiddenGenerations),
			Codec.INT.optionalFieldOf("registered", 0).forGetter(GenomeData::registered)
	).apply(i, (format, genome, visible, total, plantId, ancestors, inbreeding, lineage, streak, bloom, hidden, registered) ->
			new GenomeData(format, genome, visible, total, plantId, ancestors, inbreeding, lineage, streak.orElse(null), bloom.orElse(null), hidden,
					registered)));

	public static final StreamCodec<ByteBuf, GenomeData> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC, NbtAccounter::defaultQuota);

	public GenomeData {
		if (genome == null) throw new IllegalArgumentException("genome is required");
		visibleGeneration = Math.max(0, visibleGeneration);
		totalGeneration = Math.max(visibleGeneration, totalGeneration);
		if (ancestors == null) ancestors = Ancestors.NONE;
		inbreeding = Math.max(0, Math.min(100, inbreeding));
		if (lineage == null) lineage = Lineage.NONE;
		hiddenGenerations = Math.max(0, hiddenGenerations);
		registered = Math.max(0, registered);
	}

	public GenomeData(int format, Genome genome, int visibleGeneration, int totalGeneration, long plantId, Ancestors ancestors) {
		this(format, genome, visibleGeneration, totalGeneration, plantId, ancestors, 0, Lineage.NONE, null, null, 0, 0);
	}

	public static GenomeData of(Genome genome) {
		return new GenomeData(FORMAT, genome, 0, 0, 0L, Ancestors.NONE);
	}

	public boolean hasPlantId() {
		return plantId != 0L;
	}

	public GenomeData withPlantId(long id) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, id, ancestors, inbreeding, lineage, landStreak, lastBloom, hiddenGenerations, registered);
	}

	public GenomeData withLineage(Lineage lineage) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, plantId, ancestors, inbreeding, lineage, landStreak, lastBloom, hiddenGenerations, registered);
	}

	public GenomeData withLastBloom(LastBloom lastBloom) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, plantId, ancestors, inbreeding, lineage, landStreak, lastBloom, hiddenGenerations, registered);
	}

	/**
	 * 種にする時：株の番号と咲いた所の記録を外す（株だけが持つもの。親が同じで遺伝子も同じ種が重なるように）。
	 */
	public GenomeData asSeed() {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, 0L, ancestors, inbreeding, lineage, landStreak, null, hiddenGenerations, registered);
	}

	/** 遺伝子だけを入れ替えた写し（苗床の種を、覚えておいた付加情報から作る時など）。 */
	public GenomeData withGenome(Genome genome) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, plantId, ancestors, inbreeding, lineage, landStreak, lastBloom,
				hiddenGenerations, registered);
	}

	/** 裏で {@code generations} 世代進んだ種にする：裏を含めた世代と土地の続き（裏を含めた方）に足し、裏で進んだ数を入れる。 */
	public GenomeData plusHidden(int generations) {
		int g = Math.max(0, generations);
		return new GenomeData(format, genome, visibleGeneration, totalGeneration + g, plantId, ancestors, inbreeding, lineage,
				landStreak == null ? null : landStreak.plusHidden(g), lastBloom, hiddenGenerations + g, registered);
	}

	/** 登録番号を入れ替えた写し（0 で外す）。 */
	public GenomeData withRegistered(int registered) {
		return new GenomeData(format, genome, visibleGeneration, totalGeneration, plantId, ancestors, inbreeding, lineage, landStreak, lastBloom,
				hiddenGenerations, registered);
	}

	public boolean isRegistered() {
		return registered > 0;
	}

	/** 血の近さを比べる時の1株（設計書 4.7.1）。 */
	public Kinship.Relative relative() {
		return new Kinship.Relative(plantId, ancestors);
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
