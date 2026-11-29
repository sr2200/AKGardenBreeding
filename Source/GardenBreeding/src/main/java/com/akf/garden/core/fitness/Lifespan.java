package com.akf.garden.core.fitness;

/**
 * 品種の花の寿命（設計書 5.1.1）：初めて咲いてから枯れるまでの日数を、受けたランダムティックの数で数える。
 * ランダムティックは読み込まれている間しか来ないので、離れている間と寝ている間は寿命が進まない（設計書 5.1.6）。
 * 1日に来るランダムティックの数は {@code 24000 × randomTickSpeed ÷ 4096}（{@link CatchUp}）。
 */
public final class Lifespan {
	/** ゲームの1日のティック。 */
	public static final long DAY_TICKS = 24000L;

	private Lifespan() {
	}

	/**
	 * {@code days} 日の寿命に当たるランダムティックの数（切り上げ、1以上）。{@code days} が 0 以下か、
	 * {@code randomTickSpeed} が 0 以下（ランダムティックが来ない）なら 0（寿命なし）。
	 */
	public static int rolls(int days, int randomTickSpeed) {
		if (days <= 0 || randomTickSpeed <= 0) return 0;
		long ticks = days * DAY_TICKS * randomTickSpeed;
		long rolls = (ticks + CatchUp.BLOCKS_PER_SECTION - 1) / CatchUp.BLOCKS_PER_SECTION;
		return (int) Math.max(1, Math.min(Integer.MAX_VALUE, rolls));
	}

	/** 咲いてから {@code age} 回ランダムティックを受けた花が、寿命に届いたか。{@code limit} が 0 なら寿命なし。 */
	public static boolean reached(int age, int limit) {
		return limit > 0 && age >= limit;
	}
}
