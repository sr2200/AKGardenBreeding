package com.akf.garden.core.fitness;

/**
 * 同じバイオームで続いた世代（設計書 4.5.5 の {@code land_streak}）。種が持ち、母がどこで咲いていたかで決まる。
 *
 * @param biome   バイオーム（例 {@code minecraft:snowy_plains}）
 * @param visible 見える世代で数えた、続いた世代の数
 * @param total   裏の世代を含めて数えた、続いた世代の数
 */
public record LandStreak(String biome, int visible, int total) {
	/**
	 * 「〇〇育ち」（土地の品種）になる条件（設計書 4.5.5・8.2）。
	 *
	 * @param visible 見える世代の数（既定 3）
	 * @param total   裏を含めた世代の数（既定 5。見える世代の数より少なくはならない）
	 * @param fitness 咲いた時の適合度（既定 80）
	 */
	public record Needed(int visible, int total, int fitness) {
		public static final Needed DEFAULT = new Needed(3, 5, 80);

		public Needed {
			visible = Math.max(1, visible);
			total = Math.max(visible, total);
			fitness = Math.max(0, Math.min(100, fitness));
		}
	}

	public LandStreak {
		if (biome == null) biome = "";
		visible = Math.max(0, visible);
		total = Math.max(visible, total);
	}

	/**
	 * その株が {@code bloomBiome} で咲いた時の、自分を含めた続き。種から受け継いだ続きと同じバイオームなら1つ足し、
	 * 違えば 1 から数え直す。
	 *
	 * @param inherited 種から受け継いだ続き（無ければ {@code null}）
	 */
	public static LandStreak bloomedIn(LandStreak inherited, String bloomBiome) {
		if (inherited != null && inherited.biome.equals(bloomBiome)) {
			return new LandStreak(bloomBiome, inherited.visible + 1, inherited.total + 1);
		}
		return new LandStreak(bloomBiome, 1, 1);
	}

	/** 裏で進んだ世代を足す（段階5の裏の世代）。 */
	public LandStreak plusHidden(int generations) {
		return new LandStreak(biome, visible, total + Math.max(0, generations));
	}

	/** 「〇〇育ち」（土地の品種）の条件を既定の数で満たすか。 */
	public boolean isLandVariety(int bloomFitness) {
		return isLandVariety(bloomFitness, Needed.DEFAULT);
	}

	/** 「〇〇育ち」（土地の品種）の条件を満たすか。 */
	public boolean isLandVariety(int bloomFitness, Needed needed) {
		return visible >= needed.visible() && total >= needed.total() && bloomFitness >= needed.fitness();
	}
}
