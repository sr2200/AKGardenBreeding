package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * 野生の花（設計書 4.2.3）：どのバニラの花がどの系統になり、どんな遺伝子を持つか。
 * 段階2ではチューリップ形だけをコードに持つ。データパック {@code wild} への移し替えと、バイオームごとの適応の遺伝子は段階4。
 */
public final class WildFlowers {
	/**
	 * @param strain 系統の名前
	 * @param base   見た目どおりの1組（もう1組はここから、見た目を変えない弱い遺伝子を混ぜて作る）
	 */
	public record Wild(String strain, Haplotype base) {
		public Strain strainOrNull() {
			return ModStrains.byId(strain);
		}
	}

	/** 隠れた弱い遺伝子（見た目に出ない r・s・p など）を持つ確率。 */
	private static final double HIDDEN_RECESSIVE = 0.35;

	private static final Map<Block, Wild> WILD = new LinkedHashMap<>();

	static {
		// 赤：赤の色素・濃い、橙：赤＋黄、白：色素なし、桃：赤・淡い。適応は段階4でバイオームから決める。
		add(Blocks.RED_TULIP, "tulip", "RybD-SLlPn-111111");
		add(Blocks.ORANGE_TULIP, "tulip", "RYbD-SLlPn-111111");
		add(Blocks.WHITE_TULIP, "tulip", "rybD-SLlPn-111111");
		add(Blocks.PINK_TULIP, "tulip", "Rybd-SLlPn-111111");
	}

	private WildFlowers() {
	}

	private static void add(Block block, String strain, String base) {
		WILD.put(block, new Wild(strain, GenomeNotation.parseHaplotype(base)));
	}

	/** そのブロックが株にできる野生の花なら、その情報。できなければ {@code null}。 */
	public static Wild of(Block block) {
		return WILD.get(block);
	}

	public static Map<Block, Wild> all() {
		return java.util.Collections.unmodifiableMap(WILD);
	}

	/**
	 * 野生の花を掘った時の遺伝子。1組は見た目どおり、もう1組はところどころ弱い遺伝子に替える（見た目は変わらない。
	 * 大きさだけは足し算なので、株ごとに少し違う）。これで「両親に無い色や形が孫で出る」ことがある。
	 */
	public static GenomeData create(Wild wild, RandomGenerator random) {
		Haplotype base = wild.base();
		Haplotype.Builder other = new Haplotype.Builder(base);
		for (Locus locus : Locus.values()) {
			if (locus == Locus.SIZE1 || locus == Locus.SIZE2) {
				other.set(locus, random.nextBoolean() ? 1 : 0);
			} else if (locus.kind() == com.akf.garden.core.genome.GeneKind.BINARY && locus != Locus.DEPTH
					&& base.get(locus) == 1 && random.nextDouble() < HIDDEN_RECESSIVE) {
				other.set(locus, 0);
			}
		}
		Haplotype second = other.build();
		Genome genome = random.nextBoolean() ? new Genome(base, second) : new Genome(second, base);
		return GenomeData.of(genome);
	}

	/** 見た目どおりの純系（クリエイティブのタブ・確かめ用）。 */
	public static GenomeData pure(Wild wild) {
		return GenomeData.of(Genome.homozygous(wild.base()));
	}
}
