package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Locus;

/**
 * 遺伝子から決まる見た目（設計書 4.2.1）。色は色素の組み合わせ（{@link #pigments()}）で持ち、色の名前は
 * {@link ColorMap} で引く。咲いた時の適合度で大きさが変わる分（設計書 4.5.3）は {@link #withSize} で足す。
 *
 * @param pigments 色素のビット：赤 {@link #RED}・黄 {@link #YELLOW}・青 {@link #BLUE}（0〜7）
 */
public record Phenotype(int pigments, Depth depth, Form form, Size size, Pattern pattern, Special special) {
	public static final int RED = 1;
	public static final int YELLOW = 2;
	public static final int BLUE = 4;

	public static Phenotype of(Genome genome) {
		int pigments = (genome.hasDominant(Locus.RED) ? RED : 0)
				| (genome.hasDominant(Locus.YELLOW) ? YELLOW : 0)
				| (genome.hasDominant(Locus.BLUE) ? BLUE : 0);
		Depth depth = switch (genome.count(Locus.DEPTH, 1)) {
			case 2 -> Depth.DEEP;
			case 1 -> Depth.NORMAL;
			default -> Depth.PALE;
		};
		Form form = genome.hasDominant(Locus.FORM) ? Form.SINGLE : Form.DOUBLE;
		Size size = Size.ofCount(genome.count(Locus.SIZE1, 1) + genome.count(Locus.SIZE2, 1));
		Pattern pattern = genome.hasDominant(Locus.PATTERN) ? Pattern.PLAIN : Pattern.PICOTEE;
		Special special = Special.of(genome.count(Locus.SPECIAL, Locus.SPECIAL_RAINBOW) > 0,
				genome.count(Locus.SPECIAL, Locus.SPECIAL_GLOW) > 0);
		return new Phenotype(pigments, depth, form, size, pattern, special);
	}

	public Phenotype withSize(Size size) {
		return new Phenotype(pigments, depth, form, size, pattern, special);
	}

	public boolean hasRed() {
		return (pigments & RED) != 0;
	}

	public boolean hasYellow() {
		return (pigments & YELLOW) != 0;
	}

	public boolean hasBlue() {
		return (pigments & BLUE) != 0;
	}

	/**
	 * 変わり咲きか（設計書 4.4.1）：変異の印の付いた遺伝子を戻すと見た目が変わる株。
	 * 見た目が変わらない変異は印だけが残り、ここでは変わり咲きにならない。
	 */
	public static boolean isSport(Genome genome) {
		return genome.hasMarks() && !of(genome).equals(of(genome.beforeMutation()));
	}

	/**
	 * 見た目に出た変異の印を消した写し（設計書 4.4.1）。変わり咲きとして咲いた株が親になる時に使う。
	 * これで、その子孫がいつまでも変わり咲きと出ることは無い。見た目に出ていない印（隠れた変異）と、適応の遺伝子の印は残す。
	 * 印1つずつでは見た目が変わらず、合わせると変わる時（大きさの2か所など）は、見た目の遺伝子の印を全部消す。
	 */
	public static Genome withoutExpressedMarks(Genome genome) {
		if (!isSport(genome)) return genome;
		Phenotype now = of(genome);
		Genome out = genome;
		for (Locus locus : Locus.values()) {
			if (!locus.isAppearance() || !genome.isMarked(locus)) continue;
			if (!now.equals(of(genome.beforeMutation(locus)))) out = out.withoutMark(locus);
		}
		if (isSport(out)) {
			for (Locus locus : Locus.values()) {
				if (locus.isAppearance()) out = out.withoutMark(locus);
			}
		}
		return out;
	}
}
