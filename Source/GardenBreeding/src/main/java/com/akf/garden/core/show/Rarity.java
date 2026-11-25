package com.akf.garden.core.show;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;

/**
 * 珍しさ（設計書 7.3）：見た目に出にくい形質ほど高い点（0〜{@link #MAX}）。野生の花はたいてい色素1つ・一重・無地・中輪なので、
 * そこから離れるほど珍しい。
 */
public final class Rarity {
	public static final int MAX = 30;

	private Rarity() {
	}

	public static int of(Phenotype p) {
		int score = 0;
		if (p.hasBlue()) score += 8;
		int pigments = Integer.bitCount(p.pigments());
		score += switch (pigments) {
			case 0 -> 2;
			case 2 -> 4;
			case 3 -> 6;
			default -> 0;
		};
		if (p.form() == Form.DOUBLE) score += 5;
		if (p.pattern() == Pattern.PICOTEE) score += 5;
		if (p.depth() == Depth.PALE) score += 2;
		if (p.size() == Size.SMALL) score += 2;
		if (p.special().rainbow()) score += 15;
		if (p.special().glow()) score += 15;
		return Math.min(MAX, score);
	}
}
