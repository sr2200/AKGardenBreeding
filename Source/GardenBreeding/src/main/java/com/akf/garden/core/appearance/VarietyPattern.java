package com.akf.garden.core.appearance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 名前付き品種の見た目の型（設計書 9.2）：見た目のキー（設計書 5.2.3）の部分ごとに {@code *}（どれでもよい）が書けるもの。
 * 例：「tulip/orange/（*）/double/large/（*）/（*）」（括弧の所が *）。系統は {@code *} にできない。
 *
 * @param parts 系統・色・濃さ・形・大きさ・模様・特別の7つ。{@code null} は「どれでもよい」
 */
public record VarietyPattern(List<String> parts) {
	public static final String ANY = "*";
	/** 部分の数。 */
	public static final int PARTS = 7;
	public static final int STRAIN = 0, COLOR = 1, DEPTH = 2, FORM = 3, SIZE = 4, PATTERN = 5, SPECIAL = 6;
	/** ヒントで出す順：色・形・大きさ・濃さ・模様・特別（設計書 6.4）。 */
	private static final int[] HINT_ORDER = {COLOR, FORM, SIZE, DEPTH, PATTERN, SPECIAL};

	public VarietyPattern {
		if (parts == null || parts.size() != PARTS) throw new IllegalArgumentException("A variety pattern has 7 parts");
		if (parts.get(STRAIN) == null) throw new IllegalArgumentException("The strain of a variety pattern cannot be *");
		parts = Collections.unmodifiableList(new ArrayList<>(parts));
	}

	/** 文字から読む。読めない時は {@code null}。決まっている部分は見た目のキーと同じ名前でなければならない。 */
	public static VarietyPattern parse(String text) {
		if (text == null) return null;
		String[] p = text.split("/", -1);
		if (p.length != PARTS) return null;
		List<String> parts = new ArrayList<>(PARTS);
		for (int i = 0; i < PARTS; i++) {
			String v = p[i];
			if (v.equals(ANY)) {
				if (i == STRAIN) return null;
				parts.add(null);
				continue;
			}
			if (!valid(i, v)) return null;
			parts.add(v);
		}
		return new VarietyPattern(parts);
	}

	private static boolean valid(int part, String v) {
		if (!v.matches("[a-z0-9_.-]+")) return false;
		return switch (part) {
			case DEPTH -> Traits.Depth.byId(v) != null;
			case FORM -> Traits.Form.byId(v) != null;
			case SIZE -> Traits.Size.byId(v) != null;
			case PATTERN -> Traits.Pattern.byId(v) != null;
			case SPECIAL -> Traits.Special.byId(v) != null;
			default -> true;
		};
	}

	public String strain() {
		return parts.get(STRAIN);
	}

	public String part(int index) {
		return parts.get(index);
	}

	/** その見た目のキーが当てはまるか。 */
	public boolean matches(VarietyKey key) {
		if (key == null) return false;
		String[] k = partsOf(key);
		for (int i = 0; i < PARTS; i++) {
			String v = parts.get(i);
			if (v != null && !v.equals(k[i])) return false;
		}
		return true;
	}

	/** 同じ系統の見た目のキーで、決まっている部分（系統を除く）のうち合う数（設計書 6.6）。系統が違えば 0。 */
	public int matchCount(VarietyKey key) {
		if (key == null || !strain().equals(key.strain())) return 0;
		String[] k = partsOf(key);
		int n = 0;
		for (int i = 1; i < PARTS; i++) {
			String v = parts.get(i);
			if (v != null && v.equals(k[i])) n++;
		}
		return n;
	}

	/** 決まっている部分の数（系統を除く。多いほど詳しい）。 */
	public int specificity() {
		int n = 0;
		for (int i = 1; i < PARTS; i++) if (parts.get(i) != null) n++;
		return n;
	}

	/**
	 * ヒント（設計書 6.4）：決まっている部分を、色・形・大きさ・濃さ・模様・特別の順に {@code count} 個まで。
	 * 1つずつ「部分の番号」と「値」の組。
	 */
	public List<Hint> hint(int count) {
		List<Hint> out = new ArrayList<>();
		for (int i : HINT_ORDER) {
			if (out.size() >= count) break;
			String v = parts.get(i);
			if (v != null) out.add(new Hint(i, v));
		}
		return out;
	}

	/** ヒントの数：2 ＋ 見つけた名前付き品種の数 ÷ 4（設計書 6.4）。 */
	public static int hintCount(int namedFound) {
		return 2 + Math.max(0, namedFound) / 4;
	}

	/** ヒント1つ。 */
	public record Hint(int part, String value) {
	}

	/** {@code *} を、それぞれの部分のいちばん初めの値に置き換えた見た目のキー（確かめ用・図鑑を埋めるコマンド用）。 */
	public VarietyKey example(String defaultColor) {
		return new VarietyKey(strain(), or(COLOR, defaultColor),
				Traits.Depth.byId(or(DEPTH, Traits.Depth.NORMAL.id())), Traits.Form.byId(or(FORM, Traits.Form.SINGLE.id())),
				Traits.Size.byId(or(SIZE, Traits.Size.MEDIUM.id())), Traits.Pattern.byId(or(PATTERN, Traits.Pattern.PLAIN.id())),
				Traits.Special.byId(or(SPECIAL, Traits.Special.NONE.id())));
	}

	private String or(int part, String fallback) {
		String v = parts.get(part);
		return v == null ? fallback : v;
	}

	private static String[] partsOf(VarietyKey key) {
		return new String[] {key.strain(), key.color(), key.depth().id(), key.form().id(), key.size().id(), key.pattern().id(), key.special().id()};
	}

	@Override
	public String toString() {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < PARTS; i++) {
			if (i > 0) b.append('/');
			String v = parts.get(i);
			b.append(v == null ? ANY : v);
		}
		return b.toString();
	}
}
