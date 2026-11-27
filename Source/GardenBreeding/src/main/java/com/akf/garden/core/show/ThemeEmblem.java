package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.goal.Goal;

import java.util.List;

/**
 * お題の部のリボンの絵柄と色（設計書 7.5）。絵柄はお題のデータで決めていればそれを、無ければお題の目標から選ぶ。
 * 色はお題の色と濃さの着色の色で、明るすぎる時は見えるように暗くする。絵柄の名前は絵（{@code tools/assets/gen.js} の EMBLEMS）とそろえる。
 */
public final class ThemeEmblem {
	/** 絵柄の名前（絵のあるもの）。 */
	public static final List<String> ALL = List.of("flower", "double", "picotee", "large", "small", "sun", "snow", "drop", "moon", "leaf");
	/** 色の無いお題の絵柄の色（こげ茶）。 */
	public static final int NO_COLOR = 0x6B4A2B;
	/** これより明るい色は暗くする（0〜255 の明るさ）。 */
	static final int TOO_LIGHT = 185;

	private ThemeEmblem() {
	}

	public static boolean isKnown(String emblem) {
		return emblem != null && ALL.contains(emblem);
	}

	/**
	 * お題の絵柄。
	 *
	 * @param chosen   お題のデータで決めた絵柄（無ければ {@code null}。知らない名前なら目標から選ぶ）
	 * @param goal     お題の目標
	 * @param hasBiome 咲いた土地の決まりがあるか
	 */
	public static String of(String chosen, Goal goal, boolean hasBiome) {
		if (isKnown(chosen)) return chosen;
		var s = goal.strengthen();
		if (s.contains(Adaptation.HEAT) || s.contains(Adaptation.DRY)) return "sun";
		if (s.contains(Adaptation.COLD)) return "snow";
		if (s.contains(Adaptation.WET)) return "drop";
		if (s.contains(Adaptation.SHADE)) return "moon";
		if (hasBiome) return "leaf";
		if (goal.form() == Form.DOUBLE) return "double";
		if (goal.pattern() == Pattern.PICOTEE) return "picotee";
		if (goal.size() == Size.LARGE) return "large";
		if (goal.size() == Size.SMALL) return "small";
		return "flower";
	}

	/** お題の絵柄の色（0xRRGGBB）。 */
	public static int color(Goal goal, ColorMap colors) {
		if (goal.color() == null) return NO_COLOR;
		int rgb = colors.rgb(goal.color(), goal.depth() == null ? Depth.NORMAL : goal.depth());
		return readable(rgb);
	}

	/** 白い丸の上で見えるように、明るすぎる色を暗くする。 */
	static int readable(int rgb) {
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		int light = (r * 299 + g * 587 + b * 114) / 1000;
		if (light <= TOO_LIGHT) return rgb & 0xFFFFFF;
		double k = 0.55 * TOO_LIGHT / light;
		return ((int) (r * k) << 16) | ((int) (g * k) << 8) | (int) (b * k);
	}
}
