package com.akf.garden.core.fitness;

/**
 * 最後に咲いた時の記録（設計書 4.5.4 の {@code last_bloom}）。株だけが持つ（種には無い）。
 * 掘って鉢植え台に移しても残り、品評会の適合度やお題の「雪原で咲いた」に使う。
 *
 * @param biome   咲いたバイオーム
 * @param fitness 咲いた時の適合度
 * @param streak  咲いた時の、同じバイオームで続いた世代（自分を含む。{@link LandStreak#bloomedIn}）
 */
public record LastBloom(String biome, int fitness, LandStreak streak) {
	public LastBloom {
		if (biome == null) biome = "";
		fitness = Math.max(0, Math.min(100, fitness));
		if (streak == null) streak = new LandStreak(biome, 1, 1);
	}

	/** 「〇〇育ち」か（既定の条件）。 */
	public boolean isLandVariety() {
		return isLandVariety(LandStreak.Needed.DEFAULT);
	}

	/** 「〇〇育ち」か。 */
	public boolean isLandVariety(LandStreak.Needed needed) {
		return streak.biome().equals(biome) && streak.isLandVariety(fitness, needed);
	}
}
