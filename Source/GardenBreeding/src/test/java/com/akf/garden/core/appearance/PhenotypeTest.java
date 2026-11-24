package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Locus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PhenotypeTest {
	private static Phenotype of(String genome) {
		return Phenotype.of(GenomeNotation.parseGenome(genome));
	}

	@Test
	void oneDominantPigmentIsEnough() {
		Phenotype p = of("Rybd-SLlPn-000000/rybd-SLlPn-000000");
		assertEquals(Phenotype.RED, p.pigments());
		assertEquals("red", ColorMap.DEFAULT.colorOf(p));
	}

	@Test
	void pigmentsMix() {
		assertEquals("white", ColorMap.DEFAULT.colorOf(of("rybd-SLlPn-000000")));
		assertEquals("orange", ColorMap.DEFAULT.colorOf(of("RYbd-SLlPn-000000")));
		assertEquals("purple", ColorMap.DEFAULT.colorOf(of("RyBd-SLlPn-000000")));
		assertEquals("green", ColorMap.DEFAULT.colorOf(of("rYBd-SLlPn-000000")));
		assertEquals("brown", ColorMap.DEFAULT.colorOf(of("RYBd-SLlPn-000000")));
		assertEquals("blue", ColorMap.DEFAULT.colorOf(of("ryBd-SLlPn-000000")));
		assertEquals("yellow", ColorMap.DEFAULT.colorOf(of("rYbd-SLlPn-000000")));
	}

	@Test
	void depthShowsInBetween() {
		assertEquals(Depth.DEEP, of("rybD-SLlPn-000000").depth());
		assertEquals(Depth.NORMAL, of("rybD-SLlPn-000000/rybd-SLlPn-000000").depth());
		assertEquals(Depth.PALE, of("rybd-SLlPn-000000").depth());
	}

	@Test
	void doubleAndPatternAreRecessive() {
		assertEquals(Form.SINGLE, of("rybd-SLlPn-000000/rybd-sLlpn-000000").form());
		assertEquals(Form.DOUBLE, of("rybd-sLlPn-000000/rybd-sLlpn-000000").form());
		assertEquals(Pattern.PLAIN, of("rybd-SLlPn-000000/rybd-sLlpn-000000").pattern());
		assertEquals(Pattern.PICOTEE, of("rybd-SLlpn-000000/rybd-sLlpn-000000").pattern());
	}

	@Test
	void sizeAddsUpLargeGenes() {
		assertEquals(Size.SMALL, of("rybd-SllPn-000000").size());
		assertEquals(Size.SMALL, of("rybd-SLlPn-000000/rybd-SllPn-000000").size());
		assertEquals(Size.MEDIUM, of("rybd-SLlPn-000000").size());
		assertEquals(Size.MEDIUM, of("rybd-SLLPn-000000/rybd-SllPn-000000").size());
		assertEquals(Size.LARGE, of("rybd-SLLPn-000000/rybd-SLlPn-000000").size());
		assertEquals(Size.LARGE, of("rybd-SLLPn-000000").size());
		assertEquals(Size.LARGE, Size.MEDIUM.shifted(1));
		assertEquals(Size.LARGE, Size.LARGE.shifted(1));
		assertEquals(Size.SMALL, Size.SMALL.shifted(-1));
	}

	@Test
	void specialShowsWithOneGene() {
		assertEquals(Special.NONE, of("rybd-SLlPn-000000").special());
		assertEquals(Special.RAINBOW, of("rybd-SLlPG-000000/rybd-SLlPn-000000").special());
		assertEquals(Special.GLOW, of("rybd-SLlPLu-000000/rybd-SLlPn-000000").special());
		assertEquals(Special.RAINBOW_GLOW, of("rybd-SLlPLu-000000/rybd-SLlPG-000000").special());
	}

	@Test
	void adaptationDoesNotChangeTheLook() {
		assertEquals(of("RYbD-SLlPn-000000"), of("RYbD-SLlPn-333333"));
	}

	@Test
	void sportOnlyWhenTheLookChanged() {
		// R が r になって rr になった：変わり咲き
		Genome visible = GenomeNotation.parseGenome("r*ybd-SLlPn-000000/rybd-SLlPn-000000");
		assertTrue(Phenotype.isSport(visible));
		// rr の片方が R になって Rr：赤が出たので変わり咲き
		assertTrue(Phenotype.isSport(GenomeNotation.parseGenome("R*ybd-SLlPn-000000/rybd-SLlPn-000000")));
		// RR の片方が r になって Rr：見た目は同じ。印だけが残る
		Genome hidden = GenomeNotation.parseGenome("r*ybd-SLlPn-000000/Rybd-SLlPn-000000");
		assertFalse(Phenotype.isSport(hidden));
		assertTrue(hidden.hasMarks());
		// 適応の遺伝子の変異は見た目に出ない
		assertFalse(Phenotype.isSport(GenomeNotation.parseGenome("rybd-SLlPn-1*00000")));
		// まれな遺伝子
		assertTrue(Phenotype.isSport(GenomeNotation.parseGenome("rybd-SLlPG*-000000/rybd-SLlPn-000000")));
		assertFalse(Phenotype.isSport(GenomeNotation.parseGenome("rybd-SLlPn-000000")));
	}

	/** 設計書 4.4.1：変わり咲きとして咲いた株から取った種では、見た目に出た所の印を消す。 */
	@Test
	void expressedMarksAreClearedHiddenOnesStay() {
		// 赤が変異で出た：R の印は消え、遺伝子はそのまま
		Genome red = GenomeNotation.parseGenome("R*ybd-SLlPn-000000/rybd-SLlPn-000000");
		Genome cleared = Phenotype.withoutExpressedMarks(red);
		assertEquals(GenomeNotation.parseGenome("Rybd-SLlPn-000000/rybd-SLlPn-000000"), cleared);
		assertFalse(Phenotype.isSport(cleared));

		// 黄の印は見た目に出ていない（YY → Yy でも黄）ので残る。適応の遺伝子の印も残る
		Genome mixed = GenomeNotation.parseGenome("R*Y*bd-SLlPn-2*00000/rYbd-SLlPn-000000");
		Genome mixedCleared = Phenotype.withoutExpressedMarks(mixed);
		assertFalse(mixedCleared.isMarked(Locus.RED));
		assertTrue(mixedCleared.isMarked(Locus.YELLOW));
		assertTrue(mixedCleared.isMarked(Locus.HEAT));
		assertFalse(Phenotype.isSport(mixedCleared));

		// まれな遺伝子
		assertFalse(Phenotype.withoutExpressedMarks(GenomeNotation.parseGenome("rybd-SLlPG*-000000/rybd-SLlPn-000000"))
				.isMarked(Locus.SPECIAL));
	}

	@Test
	void notASportIsLeftAlone() {
		Genome hidden = GenomeNotation.parseGenome("r*ybd-SLlPn-000000/Rybd-SLlPn-000000");
		assertSame(hidden, Phenotype.withoutExpressedMarks(hidden));
	}

	@Test
	void marksThatOnlyShowTogetherAreCleared() {
		// 大きさの印2つ：1つずつ戻しても大輪のまま（L 3つ）、両方戻すと中輪（L 2つ）
		Genome size = GenomeNotation.parseGenome("rybd-SL*L*Pn-000000/rybd-SLLPn-000000");
		assertTrue(Phenotype.isSport(size));
		Genome cleared = Phenotype.withoutExpressedMarks(size);
		assertFalse(cleared.hasMarks());
		assertEquals(of("rybd-SLLPn-000000"), Phenotype.of(cleared));
	}

	@Test
	void varietyKeyRoundTrip() {
		VarietyKey key = VarietyKey.of("tulip", of("RYbD-sLLPn-000000"), ColorMap.DEFAULT);
		assertEquals("tulip/orange/deep/double/large/plain/none", key.toString());
		assertEquals(key, VarietyKey.parse(key.toString()));
		assertNull(VarietyKey.parse("tulip/orange/deep/double/large/plain"));
		assertNull(VarietyKey.parse("tulip/orange/very_deep/double/large/plain/none"));
		assertNull(VarietyKey.parse("Tulip/orange/deep/double/large/plain/none"));
	}

	@Test
	void colorMapHas24Colors() {
		int count = 0;
		for (String color : ColorMap.DEFAULT.colors()) {
			for (Depth depth : Depth.values()) {
				assertNotEquals(ColorMap.FALLBACK_RGB, ColorMap.DEFAULT.rgb(color, depth));
				count++;
			}
		}
		assertEquals(24, count);
		assertEquals(ColorMap.FALLBACK_RGB, ColorMap.DEFAULT.rgb("unknown", Depth.NORMAL));
		assertThrows(IllegalStateException.class, () -> ColorMap.builder().color(0, "white", 0, 0, 0).build());
	}
}
