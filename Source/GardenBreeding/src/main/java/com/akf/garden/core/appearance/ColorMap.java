package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 色の対応表（設計書 4.2.1・データパック {@code color_map}）：色素（赤・黄・青）の組み合わせから色の名前を、
 * 色の名前と濃さから着色の色（0xRRGGBB）を引く。8色 × 3段 = 24色。変えられない値。
 * 既定の表は {@link #DEFAULT}。データパックで書き換えた表は {@link #toBuilder()} から作る。
 */
public final class ColorMap {
	/** 表に無い時の色（灰色）。 */
	public static final int FALLBACK_RGB = 0x9E9E9E;

	/** 既定の表。赤＋黄＝橙、赤＋青＝紫、黄＋青＝緑、3つ全部＝茶、どれも無い＝白。 */
	public static final ColorMap DEFAULT = builder()
			.color(0, "white", 0xFFFFFF, 0xF7F3EA, 0xE8DFC8)
			.color(Phenotype.RED, "red", 0xF4A6A6, 0xE03C3C, 0x9E1B1B)
			.color(Phenotype.YELLOW, "yellow", 0xFFF3A6, 0xF5D02E, 0xD09A00)
			.color(Phenotype.BLUE, "blue", 0xA9C8F2, 0x4A7FD9, 0x223F99)
			.color(Phenotype.RED | Phenotype.YELLOW, "orange", 0xFFC896, 0xF28C28, 0xC2570C)
			.color(Phenotype.RED | Phenotype.BLUE, "purple", 0xD2B0E8, 0x9B4FCF, 0x5E2287)
			.color(Phenotype.YELLOW | Phenotype.BLUE, "green", 0xCDE8B0, 0x8CC152, 0x4E7F2A)
			.color(Phenotype.RED | Phenotype.YELLOW | Phenotype.BLUE, "brown", 0xD9B99B, 0xA0703C, 0x6B4220)
			.build();

	private final String[] names;
	private final Map<String, int[]> rgb;

	private ColorMap(String[] names, Map<String, int[]> rgb) {
		this.names = names;
		this.rgb = rgb;
	}

	/** 色素のビット（0〜7）から色の名前。 */
	public String colorOf(int pigments) {
		return names[pigments & 7];
	}

	public String colorOf(Phenotype phenotype) {
		return colorOf(phenotype.pigments());
	}

	/** 色の名前から色素のビット（0〜7。同じ名前が2つあれば小さい方）。表に無い時は -1。 */
	public int pigmentsOf(String color) {
		for (int i = 0; i < names.length; i++) {
			if (names[i].equals(color)) return i;
		}
		return -1;
	}

	/** 色の名前と濃さから着色の色。表に無い時は {@link #FALLBACK_RGB}。 */
	public int rgb(String color, Depth depth) {
		int[] values = rgb.get(color);
		return values == null ? FALLBACK_RGB : values[depth.ordinal()];
	}

	public int rgb(Phenotype phenotype) {
		return rgb(colorOf(phenotype), phenotype.depth());
	}

	/** 色の名前の着色の色（淡い・ふつう・濃いの3つ）。表に無い時は {@code null}。 */
	public int[] rgbOf(String color) {
		int[] values = rgb.get(color);
		return values == null ? null : values.clone();
	}

	/** この表をもとにした組み立て用（データパックで一部を書き換える時）。 */
	public Builder toBuilder() {
		Builder b = new Builder();
		for (int i = 0; i < names.length; i++) {
			int[] v = rgb.get(names[i]);
			b.color(i, names[i], v[0], v[1], v[2]);
		}
		return b;
	}

	/** 表にある色の名前（色素の順。重なりは1つにまとめる）。 */
	public Iterable<String> colors() {
		return rgb.keySet();
	}

	public static Builder builder() {
		return new Builder();
	}

	/** 組み立て用。データパックの読み込みでも使う。8通りの色素すべてに色を決めないと作れない。 */
	public static final class Builder {
		private final String[] names = new String[8];
		private final Map<String, int[]> rgb = new LinkedHashMap<>();

		/**
		 * @param pigments 色素のビット（0〜7）
		 * @param name     色の名前（見た目のキーに使う。小文字の英字と _）
		 * @param pale     淡い時の色
		 * @param normal   ふつうの時の色
		 * @param deep     濃い時の色
		 */
		public Builder color(int pigments, String name, int pale, int normal, int deep) {
			if (pigments < 0 || pigments > 7) throw new IllegalArgumentException("pigments must be 0-7: " + pigments);
			if (!name.matches("[a-z0-9_]+")) throw new IllegalArgumentException("Bad color name: " + name);
			names[pigments] = name;
			rgb.put(name, new int[] {pale & 0xFFFFFF, normal & 0xFFFFFF, deep & 0xFFFFFF});
			return this;
		}

		public ColorMap build() {
			for (int i = 0; i < names.length; i++) {
				if (names[i] == null) throw new IllegalStateException("No color for pigments " + i);
			}
			// 使われている色だけを、色素の順に並べる。
			Map<String, int[]> ordered = new LinkedHashMap<>();
			for (String name : names) ordered.putIfAbsent(name, rgb.get(name));
			return new ColorMap(Arrays.copyOf(names, names.length), ordered);
		}
	}
}
