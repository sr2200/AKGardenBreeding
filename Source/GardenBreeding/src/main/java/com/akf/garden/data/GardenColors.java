package com.akf.garden.data;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * 今の色の対応表（設計書 4.2.1・9.5）。既定は {@link ColorMap#DEFAULT}。データパック {@code data/<名前空間>/ak_garden/color_map/*.json}
 * で書き換える。サーバーが読み、つないでいる人に送る（{@link com.akf.garden.network.ColorMapS2C}）。サーバーでもクライアントでも、ここの表を使う。
 */
public final class GardenColors {
	/** 色素の名前（{@code pigments} に書くもの）。 */
	private static final List<String> PIGMENTS = List.of("red", "yellow", "blue");

	/** {@code #RRGGBB}（{@code #} は省ける）。 */
	public static final Codec<Integer> RGB = Codec.STRING.comapFlatMap(s -> {
		String hex = s.startsWith("#") ? s.substring(1) : s;
		if (!hex.matches("[0-9A-Fa-f]{6}")) return DataResult.error(() -> "Not a colour (#RRGGBB): " + s);
		return DataResult.success(Integer.parseInt(hex, 16));
	}, rgb -> String.format("#%06X", rgb & 0xFFFFFF));

	/** 色素の組み合わせ1つ分。 */
	public record Entry(List<String> pigments, String name, int pale, int normal, int deep) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.<Entry>create(i -> i.group(
				Codec.STRING.listOf().fieldOf("pigments").forGetter(Entry::pigments),
				Codec.STRING.fieldOf("name").forGetter(Entry::name),
				RGB.fieldOf("pale").forGetter(Entry::pale),
				RGB.fieldOf("normal").forGetter(Entry::normal),
				RGB.fieldOf("deep").forGetter(Entry::deep)
		).apply(i, Entry::new)).validate(e -> {
			if (!PIGMENTS.containsAll(e.pigments)) return DataResult.error(() -> "Unknown pigment in " + e.pigments + " (red, yellow, blue)");
			if (!e.name.matches("[a-z0-9_]+")) return DataResult.error(() -> "Bad colour name: " + e.name);
			return DataResult.success(e);
		});

		/** 色素のビット（0〜7）。 */
		public int bits() {
			int bits = 0;
			if (pigments.contains("red")) bits |= Phenotype.RED;
			if (pigments.contains("yellow")) bits |= Phenotype.YELLOW;
			if (pigments.contains("blue")) bits |= Phenotype.BLUE;
			return bits;
		}
	}

	/** データパックの1ファイル。 */
	public record Definition(List<Entry> colors) {
		public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
				Entry.CODEC.listOf().fieldOf("colors").forGetter(Definition::colors)
		).apply(i, Definition::new));
	}

	private static volatile ColorMap current = ColorMap.DEFAULT;

	private GardenColors() {
	}

	/** 今の表。 */
	public static ColorMap get() {
		return current;
	}

	/** 今の表を入れ替える（{@code null} で既定の表）。 */
	public static void replace(ColorMap map) {
		current = map == null ? ColorMap.DEFAULT : map;
	}

	/** 既定の表に、ファイルを順に上書きした表。 */
	public static ColorMap build(List<Definition> files) {
		ColorMap.Builder b = ColorMap.DEFAULT.toBuilder();
		for (Definition d : files) {
			for (Entry e : d.colors()) b.color(e.bits(), e.name(), e.pale(), e.normal(), e.deep());
		}
		return b.build();
	}
}
