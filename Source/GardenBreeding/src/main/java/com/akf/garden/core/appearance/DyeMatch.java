package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;

import java.util.Map;

/**
 * 切り花の色から、バニラの染料の名前を決める（設計書 5.3.1）。花の色の名前と濃さの表で決め、表に無い色だけ
 * いちばん近い色（{@link NearestColor}）で選ぶ。色の距離だけだと「ふつうの青 → 水色」「淡い黄 → 白」のように、
 * 見た目と合わないものが出るため。
 */
public final class DyeMatch {
	/** 色ごとに、淡い・ふつう・濃いの染料の名前（{@code red} なら {@code minecraft:red_dye}）。 */
	private static final Map<String, String[]> TABLE = Map.of(
			"white", new String[] {"white", "white", "white"},
			"red", new String[] {"pink", "red", "red"},
			"yellow", new String[] {"yellow", "yellow", "yellow"},
			"blue", new String[] {"light_blue", "blue", "blue"},
			"orange", new String[] {"orange", "orange", "orange"},
			"purple", new String[] {"magenta", "purple", "purple"},
			"green", new String[] {"lime", "lime", "green"},
			"brown", new String[] {"brown", "brown", "brown"});

	private DyeMatch() {
	}

	/**
	 * 染料の色の名前。
	 *
	 * @param color      花の色の名前
	 * @param depth      濃さ
	 * @param rgb        花の色（表に無い時に使う）
	 * @param dyeNames   選べる染料の名前
	 * @param dyeColors  それぞれの染料の色（0xRRGGBB）
	 */
	public static String dyeOf(String color, Depth depth, int rgb, String[] dyeNames, int[] dyeColors) {
		String[] row = TABLE.get(color);
		if (row != null) return row[depth.ordinal()];
		return dyeNames[NearestColor.nearest(rgb, dyeColors)];
	}
}
