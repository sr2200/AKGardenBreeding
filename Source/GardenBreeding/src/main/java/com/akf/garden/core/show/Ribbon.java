package com.akf.garden.core.show;

/**
 * 品評会の賞（設計書 7.3）：点数と基準点で決まる。基準点は図鑑が埋まるほど少し上がる（上限あり）。
 */
public enum Ribbon {
	GOLD("gold", 75), SILVER("silver", 55), BRONZE("bronze", 35), EFFORT("effort", 0);

	/** 図鑑の見た目の品種いくつごとに、基準点が 1 上がるか。 */
	public static final int VARIETIES_PER_POINT = 10;
	/** 基準点が上がる分の上限。 */
	public static final int MAX_RAISE = 10;

	private final String id;
	private final int threshold;

	Ribbon(String id, int threshold) {
		this.id = id;
		this.threshold = threshold;
	}

	public String id() {
		return id;
	}

	public int threshold() {
		return threshold;
	}

	/** 図鑑の見た目の品種の数から、基準点が上がる分（0〜{@link #MAX_RAISE}）。 */
	public static int raise(int varieties) {
		return Math.min(MAX_RAISE, Math.max(0, varieties) / VARIETIES_PER_POINT);
	}

	/** 点数の賞。努力賞より下は無い。 */
	public static Ribbon of(int score, int raise) {
		for (Ribbon r : values()) {
			if (r == EFFORT || score >= r.threshold + raise) return r;
		}
		return EFFORT;
	}

	public static Ribbon byId(String id) {
		for (Ribbon r : values()) if (r.id.equals(id)) return r;
		return null;
	}
}
