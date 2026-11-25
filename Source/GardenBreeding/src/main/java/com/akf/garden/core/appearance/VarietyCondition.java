package com.akf.garden.core.appearance;

/**
 * 名前付き品種の特別な条件（設計書 4.4.3・9.2）：咲いた時にそろっていれば、その名前付き品種が図鑑に載る。
 * 書いていない項目は見ない（{@code null}・{@code false}）。
 *
 * @param time       {@code night}（夜）・{@code day}（昼）か {@code null}
 * @param fullMoon   満月の夜
 * @param rain       雨（か雪）が降っている
 * @param snowy      雪の降る寒さの所
 * @param greenhouse 温室の中
 * @param biome      バイオームの名前か {@code null}
 */
public record VarietyCondition(String time, boolean fullMoon, boolean rain, boolean snowy, boolean greenhouse, String biome) {
	public static final VarietyCondition NONE = new VarietyCondition(null, false, false, false, false, null);

	public VarietyCondition {
		if (time != null && !time.equals("night") && !time.equals("day")) throw new IllegalArgumentException("time must be night or day: " + time);
		if (biome != null && biome.isBlank()) biome = null;
	}

	/**
	 * 咲いた時の様子。
	 *
	 * @param night      夜か
	 * @param fullMoon   満月か（夜でなければ {@code false}）
	 * @param raining    雨か雪が降っていて、空が見えるか
	 * @param snowy      雪の降る寒さか
	 * @param greenhouse 温室の中か
	 * @param biome      バイオームの名前
	 */
	public record Facts(boolean night, boolean fullMoon, boolean raining, boolean snowy, boolean greenhouse, String biome) {
	}

	public boolean isEmpty() {
		return time == null && !fullMoon && !rain && !snowy && !greenhouse && biome == null;
	}

	/** 条件がそろっているか。 */
	public boolean test(Facts f) {
		if ("night".equals(time) && !f.night()) return false;
		if ("day".equals(time) && f.night()) return false;
		if (fullMoon && !(f.night() && f.fullMoon())) return false;
		if (rain && !f.raining()) return false;
		if (snowy && !f.snowy()) return false;
		if (greenhouse && !f.greenhouse()) return false;
		return biome == null || biome.equals(f.biome());
	}
}
