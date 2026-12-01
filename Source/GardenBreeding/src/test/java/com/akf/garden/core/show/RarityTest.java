package com.akf.garden.core.show;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 7.3：珍しさの点。形質ごとの点と上限。品評会の点数と市場の値段の両方に効くので、表を固定する。 */
class RarityTest {
	/** 野生の花によくある見た目：色素1つ・ふつうの濃さ・一重・中輪・無地。 */
	private static final Phenotype WILD = new Phenotype(Phenotype.RED, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE);

	private static Phenotype pigments(int bits) {
		return new Phenotype(bits, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE);
	}

	@Test
	void wildLookIsNotRare() {
		assertEquals(0, Rarity.of(WILD));
		assertEquals(0, Rarity.of(pigments(Phenotype.YELLOW)));
		// 濃い・大きいは珍しさにならない
		assertEquals(0, Rarity.of(new Phenotype(Phenotype.RED, Depth.DEEP, Form.SINGLE, Size.LARGE, Pattern.PLAIN, Special.NONE)));
	}

	@Test
	void pigmentPoints() {
		assertEquals(2, Rarity.of(pigments(0)));
		assertEquals(8, Rarity.of(pigments(Phenotype.BLUE)));
		assertEquals(4, Rarity.of(pigments(Phenotype.RED | Phenotype.YELLOW)));
		assertEquals(12, Rarity.of(pigments(Phenotype.RED | Phenotype.BLUE)));
		assertEquals(14, Rarity.of(pigments(Phenotype.RED | Phenotype.YELLOW | Phenotype.BLUE)));
	}

	@Test
	void shapePoints() {
		assertEquals(5, Rarity.of(new Phenotype(Phenotype.RED, Depth.NORMAL, Form.DOUBLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE)));
		assertEquals(5, Rarity.of(new Phenotype(Phenotype.RED, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PICOTEE, Special.NONE)));
		assertEquals(2, Rarity.of(new Phenotype(Phenotype.RED, Depth.PALE, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE)));
		assertEquals(2, Rarity.of(WILD.withSize(Size.SMALL)));
		assertEquals(14, Rarity.of(new Phenotype(Phenotype.RED, Depth.PALE, Form.DOUBLE, Size.SMALL, Pattern.PICOTEE, Special.NONE)));
	}

	@Test
	void specialPoints() {
		assertEquals(15, Rarity.of(new Phenotype(Phenotype.RED, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.RAINBOW)));
		assertEquals(15, Rarity.of(new Phenotype(Phenotype.RED, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.GLOW)));
		assertEquals(Rarity.MAX, Rarity.of(new Phenotype(Phenotype.RED, Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.RAINBOW_GLOW)));
	}

	@Test
	void neverAboveTheMax() {
		for (int bits = 0; bits < 8; bits++) {
			for (Depth d : Depth.values()) {
				for (Form f : Form.values()) {
					for (Size s : Size.values()) {
						for (Pattern p : Pattern.values()) {
							for (Special sp : Special.values()) {
								int r = Rarity.of(new Phenotype(bits, d, f, s, p, sp));
								assertTrue(r >= 0 && r <= Rarity.MAX, r + " for " + bits + d + f + s + p + sp);
							}
						}
					}
				}
			}
		}
	}
}
