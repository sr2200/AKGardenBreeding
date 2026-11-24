package com.akf.garden.core.kinship;

import com.akf.garden.core.kinship.Kinship.Relative;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.7.1 の血の近さと近交。 */
class KinshipTest {
	private static Ancestor a(long id) {
		return new Ancestor(id, "tulip/red/deep/single/medium/plain/none", false);
	}

	private static Relative wild(long id) {
		return new Relative(id, Ancestors.NONE);
	}

	/** 子：父 {@code father}・母 {@code mother}（それぞれの先祖つき）。 */
	private static Relative child(long id, Relative father, Relative mother) {
		return new Relative(id, Ancestors.ofChild(a(father.plantId()), father.ancestors(), a(mother.plantId()), mother.ancestors()));
	}

	@Test
	void samePlantAndCuttings() {
		assertEquals(100, Kinship.of(wild(1), wild(1)));
		// 番号の無い株どうしは、同じ株とはみなさない
		assertEquals(0, Kinship.of(wild(0), wild(0)));
		assertEquals(0, Kinship.of(wild(1), wild(2)));
	}

	@Test
	void parentsAndSiblings() {
		Relative p = wild(1), q = wild(2), r = wild(3);
		Relative c1 = child(10, p, q), c2 = child(11, p, q), c3 = child(12, p, r);
		assertEquals(50, Kinship.of(p, c1));
		assertEquals(50, Kinship.of(c1, q));
		assertEquals(50, Kinship.of(c1, c2));
		assertEquals(50, Kinship.of(c2, child(13, q, p))); // 父と母が入れ替わっても同じ兄弟
		assertEquals(25, Kinship.of(c1, c3));
	}

	@Test
	void grandparentsUnclesAndCousins() {
		Relative p = wild(1), q = wild(2), r = wild(3), s = wild(4), t = wild(5);
		Relative c1 = child(10, p, q), c2 = child(11, p, q);
		Relative g1 = child(20, c1, r), g2 = child(21, c2, s);
		assertEquals(25, Kinship.of(p, g1));       // 祖父母と孫
		assertEquals(25, Kinship.of(c2, g1));      // おじと甥
		assertEquals(12, Kinship.of(g1, g2));      // いとこ
		assertEquals(0, Kinship.of(g1, child(30, s, t)));
	}

	@Test
	void selfingRaisesInbreedingStepByStep() {
		int f = 0;
		int[] expected = {50, 75, 88};
		for (int step : expected) {
			f = Kinship.childInbreeding(Kinship.SAME, f, f);
			assertEquals(step, f);
		}
	}

	@Test
	void siblingsAndOutcrossing() {
		assertEquals(25, Kinship.childInbreeding(Kinship.CLOSE, 0, 0));
		// 近交の強い株でも、関係の無い株と掛ければ 0 に戻る
		assertEquals(0, Kinship.childInbreeding(0, 88, 88));
		assertEquals(0, Kinship.childInbreeding(0, 0, 0));
	}

	@Test
	void selfPollinatedSiblingsAreClose() {
		Relative p = wild(1);
		assertEquals(50, Kinship.of(child(10, p, p), child(11, p, p)));
	}
}
