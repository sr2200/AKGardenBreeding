package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.8.1：登録番号を受け継ぐのは、見た目がすべて純系で、登録品種の親と見た目が同じ子だけ。 */
class RegistrationTest {
	private static Genome g(String text) {
		return GenomeNotation.parseGenome(text);
	}

	private static GenomeData registered(String genome, int number) {
		return GenomeData.of(g(genome)).withRegistered(number);
	}

	@Test
	void pureChildWithTheSameLookInherits() {
		Genome child = g("RybD-SLLPn-000000");
		assertEquals(4, Registration.inherited(child, List.of(registered("RybD-SLLPn-333333", 4))));
		// 適応の遺伝子が違っても、親が純系でなくても、見た目が同じならよい
		assertEquals(4, Registration.inherited(child, List.of(registered("RybD-SLLPn-000000/RybD-SLLPn-111111", 4))));
	}

	@Test
	void impureChildNeverInherits() {
		// 見た目は同じ（R が1つ以上ある）でも、純系でなければ受け継がない
		Genome child = g("RybD-SLLPn-000000/rybD-SLLPn-000000");
		assertEquals(0, Registration.inherited(child, List.of(registered("RybD-SLLPn-000000", 4))));
	}

	@Test
	void differentLookDoesNotInherit() {
		Genome child = g("RybD-SLLPn-000000");
		assertEquals(0, Registration.inherited(child, List.of(registered("rYbD-SLLPn-000000", 4))));
		assertEquals(0, Registration.inherited(child, List.of(registered("Rybd-SLLPn-000000", 4))));
		assertEquals(0, Registration.inherited(child, List.of(registered("RybD-sLLPn-000000", 4))));
		assertEquals(0, Registration.inherited(child, List.of(registered("RybD-SLLPG-000000", 4))));
	}

	@Test
	void firstMatchingParentWins() {
		Genome child = g("RybD-SLLPn-000000");
		GenomeData other = registered("rYbD-SLLPn-000000", 2);
		GenomeData first = registered("RybD-SLLPn-000000", 5);
		GenomeData second = registered("RybD-SLLPn-000000", 6);
		assertEquals(5, Registration.inherited(child, List.of(other, first, second)));
		assertEquals(6, Registration.inherited(child, List.of(second, first)));
	}

	@Test
	void unregisteredAndMissingParentsAreSkipped() {
		Genome child = g("RybD-SLLPn-000000");
		GenomeData plain = GenomeData.of(g("RybD-SLLPn-000000"));
		assertEquals(0, Registration.inherited(child, List.of(plain)));
		assertEquals(0, Registration.inherited(child, List.of()));
		assertEquals(3, Registration.inherited(child, Arrays.asList(null, plain, registered("RybD-SLLPn-000000", 3))));
	}
}
