package com.akf.garden.core.fitness;

/**
 * 品種の花の寿命（設計書 5.1.1）：初めて咲いてから枯れるまでの日数を、受けたランダムティックの数で数える。
 * ランダムティックは読み込まれている間しか来ないので、離れている間と寝ている間は寿命が進まない（設計書 5.1.6）。
 * 1日に来るランダムティックの数は {@code 24000 × randomTickSpeed ÷ 4096}（{@link CatchUp}）。
 * 寿命は花ごとに、既定の日数の ±1.5日の中でばらつく（咲いた時に決める「ずれ」。1000 分の1日で数える）。
 */
public final class Lifespan {
	/** ゲームの1日のティック。 */
	public static final long DAY_TICKS = 24000L;

	/** 寿命のずれの幅（1000 分の1日）。±1.5日（0.0.43 で ±1日から広げた）。 */
	public static final int SHIFT_RANGE = 1500;
	/** ずれを足しても、寿命はこれより短くしない（1000 分の1日。半日）。 */
	private static final long MIN_MILLI_DAYS = 500;

	private Lifespan() {
	}

	/**
	 * {@code days} 日の寿命に当たるランダムティックの数（切り上げ、1以上）。{@code days} が 0 以下か、
	 * {@code randomTickSpeed} が 0 以下（ランダムティックが来ない）なら 0（寿命なし）。
	 */
	public static int rolls(int days, int randomTickSpeed) {
		return rolls(days, 0, randomTickSpeed);
	}

	/**
	 * {@code days} 日に、花ごとのずれ {@code shift}（1000 分の1日。{@code ±SHIFT_RANGE} に収める）を足した寿命に当たるランダムティックの数
	 * （切り上げ、1以上）。ずれを足しても半日より短くはしない。{@code days} が 0 以下か、{@code randomTickSpeed} が 0 以下なら 0（寿命なし）。
	 */
	public static int rolls(int days, int shift, int randomTickSpeed) {
		if (days <= 0 || randomTickSpeed <= 0) return 0;
		long milliDays = Math.max(MIN_MILLI_DAYS, days * 1000L + Math.clamp(shift, -SHIFT_RANGE, SHIFT_RANGE));
		long ticks = milliDays * DAY_TICKS * randomTickSpeed;
		long section = 1000L * CatchUp.BLOCKS_PER_SECTION;
		long rolls = (ticks + section - 1) / section;
		return (int) Math.max(1, Math.min(Integer.MAX_VALUE, rolls));
	}

	/** 咲いてから {@code age} 回ランダムティックを受けた花が、寿命に届いたか。{@code limit} が 0 なら寿命なし。 */
	public static boolean reached(int age, int limit) {
		return limit > 0 && age >= limit;
	}
}
