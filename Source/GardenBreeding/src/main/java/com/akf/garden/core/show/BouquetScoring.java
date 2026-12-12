package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.VarietyKey;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 花束（花冠）の組み合わせの種類と点（設計書 5.10）。花瓶の花の並びも花束として数える（品評会の花束の部、設計書 7.3）。
 */
public final class BouquetScoring {
	/** 花束にできる本数。 */
	public static final int MIN_FLOWERS = 3, MAX_FLOWERS = 5;
	/** 花冠の本数。 */
	public static final int CROWN_FLOWERS = 4;

	private BouquetScoring() {
	}

	/**
	 * 花束の花1本。
	 *
	 * @param key        見た目のキー
	 * @param named      当てはまる名前付き品種の ID（無ければ {@code null}）
	 * @param registered 登録品種か
	 */
	public record Flower(VarietyKey key, String named, boolean registered) {
		public Flower {
			if (key == null) throw new IllegalArgumentException("key is required");
		}
	}

	/** 組み合わせの種類（上ほど先に当てはめる）。 */
	public enum Style {
		UNIFORM("uniform", 20), MONO("mono", 15), RAINBOW("rainbow", 15), HARMONY("harmony", 20), MIXED("mixed", 0);

		private final String id;
		private final int points;

		Style(String id, int points) {
			this.id = id;
			this.points = points;
		}

		public String id() {
			return id;
		}

		public int points() {
			return points;
		}
	}

	/** 組み合わせの種類。花が無ければ {@link Style#MIXED}。 */
	public static Style style(List<Flower> flowers, ColorMap colors) {
		if (flowers.isEmpty()) return Style.MIXED;
		Set<String> keys = new HashSet<>();
		Set<String> colorNames = new HashSet<>();
		for (Flower f : flowers) {
			keys.add(f.key().toString());
			colorNames.add(f.key().color());
		}
		if (keys.size() == 1) return Style.UNIFORM;
		if (colorNames.size() == 1) return Style.MONO;
		if (colorNames.size() >= 4) return Style.RAINBOW;
		Set<String> hued = new HashSet<>(colorNames);
		hued.remove("white");
		hued.remove("brown");
		int n = hued.size();
		if (n >= 2 && ShowScoring.harmoniousPairs(hued, colors) == n * (n - 1) / 2) return Style.HARMONY;
		return Style.MIXED;
	}

	/** 花束の点（0〜100）。花が無ければ 0。 */
	public static int score(List<Flower> flowers, ColorMap colors) {
		if (flowers.isEmpty()) return 0;
		int score = switch (Math.min(flowers.size(), MAX_FLOWERS)) {
			case 4 -> 5;
			case 5 -> 10;
			default -> 0;
		};
		score += style(flowers, colors).points();
		int raritySum = 0, bigOrDouble = 0;
		Set<String> named = new HashSet<>();
		boolean registered = false;
		for (Flower f : flowers) {
			raritySum += rarity(f.key(), colors);
			if (f.key().size() == Size.LARGE) bigOrDouble++;
			if (f.key().form() == Form.DOUBLE) bigOrDouble++;
			if (f.named() != null) named.add(f.named());
			registered |= f.registered();
		}
		score += Math.min(Rarity.MAX, raritySum / flowers.size());
		score += Math.min(20, named.size() * 5);
		score += Math.min(10, bigOrDouble * 2);
		if (registered) score += 10;
		return Math.max(0, Math.min(100, score));
	}

	/** 見た目のキーの珍しさ（色の表に無い色は白として数える）。 */
	public static int rarity(VarietyKey key, ColorMap colors) {
		int pigments = Math.max(0, colors.pigmentsOf(key.color()));
		return Rarity.of(new Phenotype(pigments, key.depth(), key.form(), key.size(), key.pattern(), key.special()));
	}
}
