package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 品評会の点数（設計書 7.3）。どの部門も 0〜100。 */
public final class ShowScoring {
	/** 色の調和で、同系色とみなす色相の差（度）。 */
	static final double ANALOGOUS = 60;
	/** 補色とみなす色相の差（度）。 */
	static final double COMPLEMENT_MIN = 150, COMPLEMENT_MAX = 210;

	private ShowScoring() {
	}

	/**
	 * 一株の部に出す株。
	 *
	 * @param look              遺伝子から決まる見た目
	 * @param pure              見た目の形質がすべて純系か
	 * @param visibleGeneration 見える世代
	 * @param bloomFitness      咲いた時の適合度（記録が無ければ 0）
	 * @param registered        登録品種か
	 */
	public record Plant(Phenotype look, boolean pure, int visibleGeneration, int bloomFitness, boolean registered) {
	}

	/** 一株の部。 */
	public static int single(Plant p) {
		int score = switch (p.look().size()) {
			case SMALL -> 0;
			case MEDIUM -> 10;
			case LARGE -> 20;
		};
		if (p.look().form() == Form.DOUBLE) score += 10;
		score += Rarity.of(p.look());
		if (p.pure()) score += 15;
		score += Math.min(10, Math.max(0, p.visibleGeneration()));
		score += Math.min(10, Math.max(0, p.bloomFitness()) / 10);
		if (p.registered()) score += 5;
		return clamp(score);
	}

	/**
	 * 庭の部の花1つ（咲いている花）。
	 *
	 * @param variety     見た目のキー
	 * @param color       色の名前
	 * @param fitness     適合度
	 * @param pure        見た目の形質がすべて純系か
	 * @param named       当てはまる名前付き品種の ID（無ければ {@code null}）
	 * @param landVariety 「〇〇育ち」か
	 */
	public record GardenFlower(String variety, String color, int fitness, boolean pure, String named, boolean landVariety) {
	}

	/** 庭の部。咲いている花が無ければ 0。 */
	public static int garden(List<GardenFlower> blooms, int withered, ColorMap colors) {
		if (blooms.isEmpty()) return 0;
		Map<String, Integer> byVariety = new HashMap<>();
		Set<String> named = new HashSet<>();
		Set<String> colorNames = new HashSet<>();
		int fitnessSum = 0, pure = 0;
		boolean land = false;
		for (GardenFlower f : blooms) {
			byVariety.merge(f.variety(), 1, Integer::sum);
			if (f.named() != null) named.add(f.named());
			colorNames.add(f.color());
			fitnessSum += f.fitness();
			if (f.pure()) pure++;
			land |= f.landVariety();
		}
		int score = Math.min(20, byVariety.size() * 2);
		score += Math.min(20, harmoniousPairs(colorNames, colors) * 4);
		score += Math.min(15, named.size() * 3);
		int largest = byVariety.values().stream().mapToInt(Integer::intValue).max().orElse(0);
		score += (int) Math.round(15.0 * largest / blooms.size() * pure / blooms.size());
		score += Math.min(20, fitnessSum / blooms.size() / 5);
		if (land) score += 5;
		score -= 2 * Math.max(0, withered);
		return clamp(score);
	}

	/** 色の組のうち、同系色か補色の組の数（白・茶は数えない）。 */
	static int harmoniousPairs(Set<String> colorNames, ColorMap colors) {
		List<Double> hues = new ArrayList<>();
		for (String c : colorNames) {
			if (c.equals("white") || c.equals("brown")) continue;
			hues.add(SpecialTint.hue(colors.rgb(c, Depth.NORMAL)) * 360.0);
		}
		int pairs = 0;
		for (int i = 0; i < hues.size(); i++) {
			for (int j = i + 1; j < hues.size(); j++) {
				double d = Math.abs(hues.get(i) - hues.get(j));
				if (d > 180) d = 360 - d;
				if (d <= ANALOGOUS || d >= COMPLEMENT_MIN && d <= COMPLEMENT_MAX) pairs++;
			}
		}
		return pairs;
	}

	/**
	 * お題の部：0.7 × お題への近さ ＋ 0.2 × 咲いた時の適合度 ＋ 土地の点 10。
	 *
	 * @param closeness    お題への近さ（0〜100）
	 * @param bloomFitness 咲いた時の適合度
	 * @param landOk       お題に土地が無いか、お題の土地で咲いた
	 */
	public static int theme(int closeness, int bloomFitness, boolean landOk) {
		return clamp((int) Math.round(0.7 * closeness + 0.2 * bloomFitness) + (landOk ? 10 : 0));
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(100, v));
	}

	/** 部門の名前（保存・言語ファイルのキー）。 */
	public enum Division {
		SINGLE("single"), GARDEN("garden"), THEME("theme"), BOUQUET("bouquet");

		private final String id;

		Division(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Division byId(String id) {
			for (Division d : values()) if (d.id.equals(id)) return d;
			return null;
		}
	}
}
