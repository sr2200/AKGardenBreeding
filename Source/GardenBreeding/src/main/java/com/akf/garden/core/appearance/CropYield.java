package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.genome.GenomeNotation;

/**
 * 品種の作物の取り入れ（設計書 5.8）。形の染色体を作物向けに読み替える：花の形（ss）は早生、大きさ（L の数）は収量、
 * 模様（pp）は種が多い。
 */
public final class CropYield {
	/** 早生の育つ速さの倍率。 */
	public static final double EARLY_GROWTH = 1.5;
	/** 取り入れで、母の適合度で決まる種の数に足す数。作物は1年草なので、ふつうに育てば血が途切れないようにする。 */
	public static final int BASE_EXTRA_SEEDS = 1;
	/** 種が多い株が、さらに足す数。 */
	public static final int MANY_SEEDS_BONUS = 1;

	private CropYield() {
	}

	/**
	 * 取れる作物の数。
	 *
	 * @param bySize 収量 少・中・多 の時の数（3つ）
	 * @param size   咲いた時の大きさ（適合度で1段変わることがある、設計書 4.5.3）
	 */
	public static int produce(int[] bySize, Size size) {
		if (bySize == null || bySize.length != Size.values().length) throw new IllegalArgumentException("Need one count per size");
		return Math.max(0, bySize[size.ordinal()]);
	}

	/** 母の適合度で決まる種の数に足す数（設計書 5.8）。 */
	public static int extraSeeds(Pattern pattern) {
		return BASE_EXTRA_SEEDS + (pattern == Pattern.PICOTEE ? MANY_SEEDS_BONUS : 0);
	}

	/** 早生か（ss）。 */
	public static boolean isEarly(Form form) {
		return form == Form.DOUBLE;
	}

	/** 確かめ用：遺伝子の文字（{@link GenomeNotation}）から、その株の見た目。 */
	static Phenotype look(String genes) {
		return Phenotype.of(GenomeNotation.parseGenome(genes));
	}
}
