package com.akf.garden.core.kinship;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.7.3 の家系の印。 */
class LineageTest {
	private static final String DESERT = "minecraft:desert";
	private static final String SNOW = "minecraft:snowy_plains";

	@Test
	void childTakesHalfOfEach() {
		Lineage child = Lineage.child(Lineage.wild(1, DESERT), Lineage.wild(2, SNOW));
		assertEquals(0.5, child.shareOf(DESERT), 1e-9);
		assertEquals(0.5, child.shareOf(SNOW), 1e-9);
		Lineage back = Lineage.child(child, Lineage.wild(1, DESERT));
		assertEquals(0.75, back.shareOf(DESERT), 1e-9);
		assertEquals(DESERT, back.byBiome().keySet().iterator().next());
	}

	@Test
	void selfingKeepsTheLineage() {
		Lineage a = Lineage.child(Lineage.wild(1, DESERT), Lineage.wild(2, SNOW));
		assertEquals(a, Lineage.child(a, a));
	}

	@Test
	void keepsTheEightLargest() {
		Lineage l = Lineage.wild(1, DESERT);
		for (int i = 2; i <= 12; i++) l = Lineage.child(l, Lineage.wild(i, SNOW));
		assertEquals(Lineage.MAX, l.entries().size());
		// 最後に入れた家系がいちばん多い
		assertEquals(12, l.entries().getFirst().id());
		for (int i = 1; i < l.entries().size(); i++) {
			assertTrue(l.entries().get(i - 1).share() >= l.entries().get(i).share());
		}
	}

	@Test
	void sameBiomeAddsUp() {
		Lineage l = Lineage.child(Lineage.wild(1, DESERT), Lineage.wild(2, DESERT));
		Map<String, Double> byBiome = l.byBiome();
		assertEquals(1, byBiome.size());
		assertEquals(1.0, byBiome.get(DESERT), 1e-9);
		assertTrue(Lineage.NONE.isEmpty());
		assertEquals(0.5, Lineage.child(Lineage.NONE, Lineage.wild(3, SNOW)).shareOf(SNOW), 1e-9);
	}

	/** 苗床の親（3株以上）は同じ割合で混ぜる（設計書 5.1.3）。 */
	@Test
	void mixSharesEvenly() {
		Lineage l = Lineage.mix(List.of(Lineage.wild(1, DESERT), Lineage.wild(2, SNOW), Lineage.wild(3, SNOW)));
		assertEquals(1 / 3.0, l.shareOf(DESERT), 1e-9);
		assertEquals(2 / 3.0, l.shareOf(SNOW), 1e-9);
		assertEquals(Lineage.child(Lineage.wild(1, DESERT), Lineage.wild(2, SNOW)),
				Lineage.mix(List.of(Lineage.wild(1, DESERT), Lineage.wild(2, SNOW))));
	}

	/** 花の血の種類は、もとの野生の花の違う家系の数（設計書 4.4.3）。 */
	@Test
	void kindsCountDifferentWildFlowers() {
		Lineage twoOxeyes = Lineage.child(Lineage.wild(1, DESERT, "ak_garden:oxeye_daisy"), Lineage.wild(2, SNOW, "ak_garden:oxeye_daisy"));
		assertEquals(1, twoOxeyes.kinds());
		Lineage cross = Lineage.child(twoOxeyes, Lineage.wild(3, SNOW, "ak_garden:dandelion"));
		assertEquals(2, cross.kinds());
		assertEquals("ak_garden:dandelion", cross.entries().getFirst().wild());
		// もとの野生の花が分からない家系は、1つずつ別に数える
		assertEquals(3, Lineage.child(cross, Lineage.wild(4, SNOW)).kinds());
		assertEquals(0, Lineage.NONE.kinds());
	}
}
