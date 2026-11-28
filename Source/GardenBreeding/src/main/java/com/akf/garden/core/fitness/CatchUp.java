package com.akf.garden.core.fitness;

import java.util.random.RandomGenerator;

/**
 * 離れている間・寝ている間の育ち（設計書 5.1.6）：過ぎた時間に来たはずのランダムティックの数。
 * 1つのブロックには、1ティックに {@code randomTickSpeed / 4096} 回ランダムティックが来る（16×16×16 の区切りごとに
 * {@code randomTickSpeed} か所を選ぶため）。割り切れない分は、その割合の確率で1回足す。
 */
public final class CatchUp {
	/** 区切り1つのブロックの数。 */
	public static final int BLOCKS_PER_SECTION = 16 * 16 * 16;

	private CatchUp() {
	}

	/** {@code elapsedTicks} の間に来たはずのランダムティックの数（多くても {@code max}）。 */
	public static int rolls(long elapsedTicks, int randomTickSpeed, int max, RandomGenerator random) {
		if (elapsedTicks <= 0 || randomTickSpeed <= 0 || max <= 0) return 0;
		// 掛け算があふれないように、上限を超えるだけの時間で打ち切る
		long enough = (long) (max + 1) * BLOCKS_PER_SECTION / randomTickSpeed + 1;
		long ticks = Math.min(elapsedTicks, enough) * randomTickSpeed;
		long whole = ticks / BLOCKS_PER_SECTION;
		long rest = ticks % BLOCKS_PER_SECTION;
		if (rest > 0 && random.nextInt(BLOCKS_PER_SECTION) < rest) whole++;
		return (int) Math.min(max, whole);
	}
}
