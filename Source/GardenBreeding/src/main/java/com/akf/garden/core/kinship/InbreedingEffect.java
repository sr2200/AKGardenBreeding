package com.akf.garden.core.kinship;

/**
 * 近交で弱る仕組み（設計書 4.7.2）：近交が {@code mild} 以上で丈夫さ -1、{@code strong} 以上で丈夫さ -2 と種の数 -1。
 *
 * @param enabled 弱るかどうか（切ると弱らない）
 * @param mild    丈夫さ -1 になる近交（既定 50）
 * @param strong  丈夫さ -2 と種の数 -1 になる近交（既定 75）
 */
public record InbreedingEffect(boolean enabled, int mild, int strong) {
	public static final InbreedingEffect DEFAULT = new InbreedingEffect(true, 50, 75);
	public static final InbreedingEffect OFF = new InbreedingEffect(false, 50, 75);

	public InbreedingEffect {
		mild = Math.max(0, Math.min(100, mild));
		strong = Math.max(mild, Math.min(100, strong));
	}

	/** 丈夫さから引く数（0〜2）。 */
	public int hardinessPenalty(int inbreeding) {
		if (!enabled) return 0;
		if (inbreeding >= strong) return 2;
		if (inbreeding >= mild) return 1;
		return 0;
	}

	/** 種の数から引く数（0〜1）。 */
	public int seedPenalty(int inbreeding) {
		return enabled && inbreeding >= strong ? 1 : 0;
	}
}
