package com.akf.garden.core.genome;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.2・4.4.1：染色体1組と1株の基本の操作（範囲の補正・変異の印・変異の前に戻す）。 */
class GenomeTest {
	private static Genome g(String text) {
		return GenomeNotation.parseGenome(text);
	}

	private static Haplotype h(String text) {
		return GenomeNotation.parseHaplotype(text);
	}

	@Test
	void haplotypeClampsValuesToTheGeneKind() {
		// 色 4・形 5・適応 6 の順。範囲の外は補正する
		Haplotype hap = Haplotype.of(5, -1, 1, 0, 1, 1, 0, 1, 7, 9, -3, 3, 0, 2, 1);
		assertEquals(1, hap.get(Locus.RED));
		assertEquals(0, hap.get(Locus.YELLOW));
		assertEquals(Locus.SPECIAL_GLOW, hap.get(Locus.SPECIAL));
		assertEquals(3, hap.get(Locus.HEAT));
		assertEquals(0, hap.get(Locus.COLD));
		assertEquals(3, hap.with(Locus.SHADE, 10).get(Locus.SHADE));
		assertEquals(1, hap.with(Locus.BLUE, 2).get(Locus.BLUE));
	}

	@Test
	void haplotypeNeedsEveryGene() {
		assertThrows(IllegalArgumentException.class, () -> Haplotype.of(1, 0, 1));
		assertThrows(IllegalArgumentException.class, () -> Haplotype.of(new int[Locus.COUNT + 1]));
	}

	@Test
	void marksOutsideTheLociAreDropped() {
		Haplotype hap = Haplotype.of(new int[Locus.COUNT], -1);
		assertEquals((1 << Locus.COUNT) - 1, hap.marks());
		for (Locus locus : Locus.values()) assertTrue(hap.isMarked(locus));
		assertFalse(hap.withMarks(0).hasMarks());
	}

	@Test
	void haplotypeIsImmutable() {
		Haplotype base = h("RYbD-SLlPn-012301");
		Haplotype changed = base.with(Locus.RED, 0).withMark(Locus.HEAT, true);
		assertEquals("RYbD-SLlPn-012301", base.toString());
		assertEquals("rYbD-SLlPn-0*12301", changed.toString());
		int[] values = base.values();
		values[0] = 0;
		assertEquals(1, base.get(Locus.RED), "values() must be a copy");
		assertEquals("rYbD-SLlPn-0*12301", changed.withMark(Locus.RED, false).toString());
	}

	@Test
	void equalityIncludesMarks() {
		Haplotype a = h("RYbD-SLlPn-012301");
		Haplotype marked = h("R*YbD-SLlPn-012301");
		assertNotEquals(a, marked);
		assertEquals(a, marked.withMarks(0));
		assertEquals(a.hashCode(), marked.withMarks(0).hashCode());
		assertEquals(marked, h("R*YbD-SLlPn-012301"));
	}

	@Test
	void builderCopiesTheGeneWithItsMark() {
		Haplotype to = h("rybd-sllpn-000000");
		Haplotype from = h("R*YbD-SLlPG*-333333");
		Haplotype built = new Haplotype.Builder(to).copy(from, Locus.RED).copy(from, Locus.SPECIAL).copy(from, Locus.HEAT).build();
		assertEquals("R*ybd-sllpG*-300000", built.toString());
		// 印の無い遺伝子を写すと、前にあった印は消える
		Haplotype cleared = new Haplotype.Builder(built).copy(to, Locus.RED).build();
		assertEquals("rybd-sllpG*-300000", cleared.toString());
		// set・mark で作り直しても、元の組は変わらない
		Haplotype.Builder b = new Haplotype.Builder(to);
		b.set(Locus.WET, 9).mark(Locus.WET);
		assertEquals(3, b.get(Locus.WET));
		assertEquals("rybd-sllpn-0003*00", b.build().toString());
		assertEquals("rybd-sllpn-000000", to.toString());
	}

	@Test
	void genomeNeedsBothHaplotypes() {
		Haplotype hap = h("RYbD-SLlPn-012301");
		assertThrows(IllegalArgumentException.class, () -> new Genome(hap, null));
		assertThrows(IllegalArgumentException.class, () -> new Genome(null, hap));
		Genome pure = Genome.homozygous(hap);
		assertSame(pure.father(), pure.mother());
	}

	@Test
	void countSumAndDominant() {
		Genome genome = g("RYbD-SLlPG-012301/rYbd-sLlPLu-321000");
		assertEquals(1, genome.count(Locus.RED, 1));
		assertEquals(2, genome.count(Locus.YELLOW, 1));
		assertEquals(0, genome.count(Locus.BLUE, 1));
		assertTrue(genome.hasDominant(Locus.RED));
		assertFalse(genome.hasDominant(Locus.BLUE));
		assertEquals(1, genome.count(Locus.SPECIAL, Locus.SPECIAL_RAINBOW));
		assertEquals(1, genome.count(Locus.SPECIAL, Locus.SPECIAL_GLOW));
		assertEquals(3, genome.sum(Locus.HEAT));
		assertEquals(3, genome.sum(Locus.COLD));
		assertEquals(1, genome.sum(Locus.HARDINESS));
		assertTrue(genome.isPure(Locus.YELLOW));
		assertFalse(genome.isPure(Locus.RED));
	}

	@Test
	void beforeMutationRevertsEveryMarkedAppearanceGene() {
		Genome genome = g("R*YbD-SLlPG*-0123*01/rybd*-sllpn-000000");
		assertTrue(genome.hasMarks());
		Genome before = genome.beforeMutation();
		// あるか無いかは反対、特別は n、適応の遺伝子は値をそのままにして印だけ消す
		assertEquals("rYbD-SLlPn-012301/rybD-sllpn-000000", before.toString());
		assertFalse(before.hasMarks());
	}

	@Test
	void beforeMutationOfOneLocusKeepsTheOtherMarks() {
		Genome genome = g("R*YbD-SLlPG*-012301/rybd*-sllpn-000000");
		assertEquals("rYbD-SLlPG*-012301/rybd*-sllpn-000000", genome.beforeMutation(Locus.RED).toString());
		assertEquals("R*YbD-SLlPn-012301/rybd*-sllpn-000000", genome.beforeMutation(Locus.SPECIAL).toString());
		assertEquals("R*YbD-SLlPG*-012301/rybD-sllpn-000000", genome.beforeMutation(Locus.DEPTH).toString());
		// 印の無い場所を戻しても何も変わらない
		assertEquals(genome, genome.beforeMutation(Locus.BLUE));
	}

	@Test
	void markRemovalKeepsTheGenes() {
		Genome genome = g("R*YbD-SLlPG*-0123*01/R*ybd-sllpn-000000");
		assertTrue(genome.isMarked(Locus.RED));
		Genome noRed = genome.withoutMark(Locus.RED);
		assertEquals("RYbD-SLlPG*-0123*01/Rybd-sllpn-000000", noRed.toString());
		assertFalse(noRed.isMarked(Locus.RED));
		assertTrue(noRed.isMarked(Locus.WET));
		Genome none = genome.withoutMarks();
		assertFalse(none.hasMarks());
		assertEquals("RYbD-SLlPG-012301/Rybd-sllpn-000000", none.toString());
	}

	@Test
	void appearancePureLooksAtEverySizeGene() {
		assertFalse(g("RYbD-SLlPn-000000/RYbD-SLLPn-000000").isAppearancePure());
		assertFalse(g("RYbD-SLlPn-000000/RYbD-SLlpn-000000").isAppearancePure());
		// 適応の遺伝子・変異の印は見ない
		assertTrue(g("R*YbD-SLlPn-333333/RYbD-SLlPn-000000").isAppearancePure());
	}
}
