package com.akf.garden.core.goal;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 目標の札に書いた目標（設計書 4.9）。書いていない項目は {@code null}（「どれでもよい」）。
 *
 * @param color      色の名前（{@link com.akf.garden.core.appearance.ColorMap}。例 {@code red}）
 * @param depth      濃さ
 * @param form       形（一重・八重）
 * @param size       大きさ
 * @param pattern    模様
 * @param strengthen 強めたい適応。苗床ではこの適応の「強すぎる」を減点しない
 */
public record Goal(String color, Depth depth, Form form, Size size, Pattern pattern, Set<Adaptation> strengthen) {
	/** 何も書いていない札。 */
	public static final Goal ANY = new Goal(null, null, null, null, null, Set.of());

	public Goal {
		if (color != null && color.isBlank()) color = null;
		strengthen = strengthen == null || strengthen.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(strengthen));
	}

	/** 何も書いていないか。 */
	public boolean isEmpty() {
		return color == null && depth == null && form == null && size == null && pattern == null && strengthen.isEmpty();
	}

	/** 書いた項目の数（近さの平均を取る数）。 */
	public int itemCount() {
		int n = strengthen.size();
		if (color != null) n++;
		if (depth != null) n++;
		if (form != null) n++;
		if (size != null) n++;
		if (pattern != null) n++;
		return n;
	}

	public Goal withColor(String color) {
		return new Goal(color, depth, form, size, pattern, strengthen);
	}

	public Goal withDepth(Depth depth) {
		return new Goal(color, depth, form, size, pattern, strengthen);
	}

	public Goal withForm(Form form) {
		return new Goal(color, depth, form, size, pattern, strengthen);
	}

	public Goal withSize(Size size) {
		return new Goal(color, depth, form, size, pattern, strengthen);
	}

	public Goal withPattern(Pattern pattern) {
		return new Goal(color, depth, form, size, pattern, strengthen);
	}

	/** {@code adaptation} を強めたい適応に入れる・外す。 */
	public Goal withStrengthen(Adaptation adaptation, boolean on) {
		EnumSet<Adaptation> set = strengthen.isEmpty() ? EnumSet.noneOf(Adaptation.class) : EnumSet.copyOf(strengthen);
		if (on) set.add(adaptation);
		else set.remove(adaptation);
		return new Goal(color, depth, form, size, pattern, set);
	}

	/** 強めたい適応を、宣言の順に並べたもの（保存・表示の順をそろえる）。 */
	public List<Adaptation> strengthenInOrder() {
		return strengthen.isEmpty() ? List.of() : List.copyOf(EnumSet.copyOf(strengthen));
	}
}
