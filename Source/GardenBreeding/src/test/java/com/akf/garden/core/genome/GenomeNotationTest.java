package com.akf.garden.core.genome;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GenomeNotationTest {
	@Test
	void formatsAndParsesBackTheSame() {
		String text = "RYbD-SLlPn-012301/rybd-sllpLu-321000";
		Genome genome = GenomeNotation.parseGenome(text);
		assertEquals(text, GenomeNotation.format(genome));
		assertEquals(1, genome.father().get(Locus.RED));
		assertEquals(0, genome.mother().get(Locus.RED));
		assertEquals(Locus.SPECIAL_GLOW, genome.mother().get(Locus.SPECIAL));
		assertEquals(3, genome.mother().get(Locus.HEAT));
		assertEquals(3, genome.sum(Locus.COLD));
	}

	@Test
	void marksArePartOfTheText() {
		Genome genome = GenomeNotation.parseGenome("R*YbD-SLlPG*-0123*01/rybd-sllpn-000000");
		assertTrue(genome.father().isMarked(Locus.RED));
		assertTrue(genome.father().isMarked(Locus.SPECIAL));
		assertTrue(genome.father().isMarked(Locus.WET));
		assertFalse(genome.father().isMarked(Locus.YELLOW));
		assertFalse(genome.mother().hasMarks());
		assertEquals("R*YbD-SLlPG*-0123*01/rybd-sllpn-000000", genome.toString());
	}

	@Test
	void oneHaplotypeMeansPure() {
		Genome genome = GenomeNotation.parseGenome("RYBD-SLLPn-111111");
		assertEquals(genome.father(), genome.mother());
		assertTrue(genome.isAppearancePure());
	}

	@Test
	void rejectsBadText() {
		assertThrows(IllegalArgumentException.class, () -> GenomeNotation.parseGenome("RYbD-SLlPn"));
		assertThrows(IllegalArgumentException.class, () -> GenomeNotation.parseGenome("RYbX-SLlPn-012301"));
		assertThrows(IllegalArgumentException.class, () -> GenomeNotation.parseGenome("RYbD-SLlPn-412301"));
		assertThrows(IllegalArgumentException.class, () -> GenomeNotation.parseGenome("RYb-SLlPn-012301"));
	}

	@Test
	void lociFollowTheDesignOrder() {
		assertEquals(4, ChromosomeType.COLOR.length());
		assertEquals(5, ChromosomeType.SHAPE.length());
		assertEquals(6, ChromosomeType.ADAPT.length());
		assertEquals(0, Locus.RED.index());
		assertEquals(3, Locus.DEPTH.index());
		assertEquals(4, Locus.SPECIAL.index());
		assertEquals(5, Locus.HARDINESS.index());
		assertEquals(Locus.WET, Locus.byId("wet"));
	}

	@Test
	void appearancePureIgnoresSpecialAndAdaptation() {
		Genome genome = GenomeNotation.parseGenome("RYbD-SLlPG-312301/RYbD-SLlPn-000000");
		assertTrue(genome.isAppearancePure());
		Genome notPure = GenomeNotation.parseGenome("RYbD-SLlPn-000000/RYbd-SLlPn-000000");
		assertFalse(notPure.isAppearancePure());
	}
}
