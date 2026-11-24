package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;

/**
 * 見た目のキー（設計書 5.2.3）：系統・色・濃さ・形・大きさ・模様・特別を {@code /} でつなげた文字。
 * 例：{@code tulip/orange/deep/double/large/plain/none}。切り花の {@code ak_garden:variety} と、名前付き品種のデータに使う。
 *
 * @param strain 系統の名前（データパック {@code strain} のパス。例 {@code tulip}）
 * @param color  色の名前（{@link ColorMap}）
 */
public record VarietyKey(String strain, String color, Depth depth, Form form, Size size, Pattern pattern, Special special) {
	private static final String NAME = "[a-z0-9_.-]+";

	public VarietyKey {
		if (strain == null || !strain.matches(NAME)) throw new IllegalArgumentException("Bad strain: " + strain);
		if (color == null || !color.matches(NAME)) throw new IllegalArgumentException("Bad color: " + color);
		if (depth == null || form == null || size == null || pattern == null || special == null) {
			throw new IllegalArgumentException("All parts of a variety key are required");
		}
	}

	public static VarietyKey of(String strain, Phenotype phenotype, ColorMap colors) {
		return new VarietyKey(strain, colors.colorOf(phenotype), phenotype.depth(), phenotype.form(), phenotype.size(),
				phenotype.pattern(), phenotype.special());
	}

	/** 文字から読む。読めない時は {@code null}。 */
	public static VarietyKey parse(String text) {
		if (text == null) return null;
		String[] p = text.split("/", -1);
		if (p.length != 7) return null;
		Depth depth = Depth.byId(p[2]);
		Form form = Form.byId(p[3]);
		Size size = Size.byId(p[4]);
		Pattern pattern = Pattern.byId(p[5]);
		Special special = Special.byId(p[6]);
		if (depth == null || form == null || size == null || pattern == null || special == null) return null;
		if (!p[0].matches(NAME) || !p[1].matches(NAME)) return null;
		return new VarietyKey(p[0], p[1], depth, form, size, pattern, special);
	}

	@Override
	public String toString() {
		return strain + "/" + color + "/" + depth.id() + "/" + form.id() + "/" + size.id() + "/" + pattern.id() + "/" + special.id();
	}
}
