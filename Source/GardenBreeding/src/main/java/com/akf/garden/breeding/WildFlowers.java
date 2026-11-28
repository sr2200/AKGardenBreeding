package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.fitness.Environment;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.WildGenes;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * 野生の花（設計書 4.2.3・9章）：どのバニラの花がどの系統になり、どんな見た目の遺伝子を持つか。データパック
 * {@code data/<名前空間>/ak_garden/wild/*.json} から読み（{@link com.akf.garden.data.GardenData}）、{@code /reload} で読み直す。
 * 適応の遺伝子は、掘った所の環境に合わせて決める（{@link WildGenes}）。
 */
public final class WildFlowers {
	/**
	 * 野生の花1種類。
	 *
	 * @param id              ID（データパックのファイルの場所。家系の印に入れる、設計書 4.7.3）
	 * @param strain          系統の名前
	 * @param base            見た目どおりの1組（適応の遺伝子は掘った所で決めるので、ここでは 0）
	 * @param hardiness       丈夫さ（1組あたり 0〜3。既定 1）
	 * @param hiddenRecessive 隠れた弱い遺伝子（見た目に出ない r・s・p など）を持つ確率（既定 0.35）
	 */
	public record Wild(String id, String strain, Haplotype base, int hardiness, double hiddenRecessive) {
		public Strain strainOrNull() {
			return ModStrains.byId(strain);
		}
	}

	/**
	 * データパックの1ファイル。
	 *
	 * <pre>
	 * { "blocks": ["minecraft:red_tulip"], "strain": "tulip", "genes": "RybD-SLlPn", "hardiness": 1, "hidden_recessive": 0.35 }
	 * </pre>
	 * {@code genes} は色の染色体と形の染色体（1組。{@link GenomeNotation} の書き方から適応の染色体を除いたもの）。
	 */
	public record Definition(List<Identifier> blocks, String strain, Haplotype genes, int hardiness, double hiddenRecessive) {
		public static final Codec<Haplotype> APPEARANCE_CODEC = Codec.STRING.comapFlatMap(Definition::parseAppearance, Definition::formatAppearance);

		public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
				Identifier.CODEC.listOf().fieldOf("blocks").forGetter(Definition::blocks),
				Codec.STRING.fieldOf("strain").forGetter(Definition::strain),
				APPEARANCE_CODEC.fieldOf("genes").forGetter(Definition::genes),
				Codec.intRange(0, 3).optionalFieldOf("hardiness", 1).forGetter(Definition::hardiness),
				Codec.doubleRange(0, 1).optionalFieldOf("hidden_recessive", 0.35).forGetter(Definition::hiddenRecessive)
		).apply(i, Definition::new));

		private static DataResult<Haplotype> parseAppearance(String text) {
			try {
				return DataResult.success(GenomeNotation.parseHaplotype(text.trim() + "-000000"));
			} catch (IllegalArgumentException e) {
				return DataResult.error(e::getMessage);
			}
		}

		private static String formatAppearance(Haplotype h) {
			String full = GenomeNotation.format(h);
			return full.substring(0, full.lastIndexOf('-'));
		}

		public Wild toWild(Identifier id) {
			return new Wild(id.toString(), strain, genes, hardiness, hiddenRecessive);
		}
	}

	private static volatile Map<Block, Wild> wild = Map.of();

	private WildFlowers() {
	}

	/** データパックを読んだあとに入れ替える。 */
	public static void replace(Map<Block, Wild> loaded) {
		wild = Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
	}

	/** そのブロックが株にできる野生の花なら、その情報。できなければ {@code null}。サーバーでだけ分かる。 */
	public static Wild of(Block block) {
		return wild.get(block);
	}

	public static Map<Block, Wild> all() {
		return wild;
	}

	/**
	 * 野生の花を掘った時の遺伝子（設計書 4.2.3）。見た目は1組が見た目どおり、もう1組はところどころ弱い遺伝子に替え、
	 * 適応は掘った所の環境に合わせる。家系の印を新しく1つ付ける（もとのバイオームつき、設計書 4.7.3）。
	 */
	public static GenomeData create(Wild wild, Environment environment, String biome, RandomGenerator random) {
		Genome genome = WildGenes.create(wild.base(), environment, wild.hardiness(), wild.hiddenRecessive(), random);
		long lineageId;
		do {
			lineageId = random.nextLong();
		} while (lineageId == 0L);
		return GenomeData.of(genome).withLineage(Lineage.wild(lineageId, biome, wild.id()));
	}
}
