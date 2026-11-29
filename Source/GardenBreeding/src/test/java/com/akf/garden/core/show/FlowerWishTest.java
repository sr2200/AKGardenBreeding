package com.akf.garden.core.show;

import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.genome.GenomeNotation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 11.4：村人の依頼のお題（ほしい株の姿）。 */
class FlowerWishTest {
	@Test
	void savedFormRoundTrips() {
		FlowerWish wish = new FlowerWish("tulip", "red", true, false, true, Adaptation.COLD);
		assertEquals("strain=tulip;color=red;double;picotee;adapt=cold", wish.format());
		assertEquals(wish, FlowerWish.parse(wish.format()));
		FlowerWish plain = new FlowerWish("rose", "white", false, false, false, null);
		assertEquals(plain, FlowerWish.parse(plain.format()));
	}

	@Test
	void badTextIsRejected() {
		assertNull(FlowerWish.parse("color=red"));
		assertNull(FlowerWish.parse("strain=tulip;color=red;adapt=windy"));
		assertNull(FlowerWish.parse("strain=tulip;color=red;sparkly"));
		assertNull(FlowerWish.parse(null));
	}

	@Test
	void acceptsOnlyTheWishedPlant() {
		FlowerWish wish = new FlowerWish("tulip", "red", true, false, false, Adaptation.COLD);
		// red double, cold 2+2 = 4
		assertTrue(wish.accepts("tulip", "red", GenomeNotation.parseGenome("RybD-sLlPn-020001")));
		assertFalse(wish.accepts("rose", "red", GenomeNotation.parseGenome("RybD-sLlPn-020001")), "another strain");
		assertFalse(wish.accepts("tulip", "orange", GenomeNotation.parseGenome("RybD-sLlPn-020001")), "another colour");
		assertFalse(wish.accepts("tulip", "red", GenomeNotation.parseGenome("RybD-SLlPn-020001")), "single");
		assertFalse(wish.accepts("tulip", "red", GenomeNotation.parseGenome("RybD-sLlPn-010001")), "cold only 2");
	}

	@Test
	void largeMeansTheGenesNotTheBloom() {
		FlowerWish wish = new FlowerWish("daisy", "yellow", false, true, false, null);
		assertTrue(wish.accepts("daisy", "yellow", GenomeNotation.parseGenome("rYbD-SLLPn-000001")));
		assertFalse(wish.accepts("daisy", "yellow", GenomeNotation.parseGenome("rYbD-SLlPn-000001")));
	}

	@Test
	void harderWishesAreWorthMore() {
		double plain = new FlowerWish("tulip", "red", false, false, false, null).value(1);
		double doubled = new FlowerWish("tulip", "red", true, false, false, null).value(1);
		double hardy = new FlowerWish("tulip", "red", true, false, false, Adaptation.COLD).value(1);
		assertTrue(plain >= FlowerWish.PLANT_PRICE * FlowerWish.WISH_BONUS);
		assertTrue(doubled > plain);
		assertEquals(doubled * FlowerWish.ADAPTATION_BONUS, hardy, 1e-9);
	}

	@Test
	void randomWishUsesTheVillagesLand() {
		Random random = new Random(7);
		for (int i = 0; i < 200; i++) {
			FlowerWish wish = FlowerWish.random(List.of("tulip"), List.of("red", "blue"), List.of(Adaptation.COLD), random);
			assertEquals("tulip", wish.strain());
			assertTrue(wish.adaptation() == null || wish.adaptation() == Adaptation.COLD);
			assertEquals(wish, FlowerWish.parse(wish.format()));
		}
	}

	@Test
	void suitedAdaptations() {
		assertEquals(List.of(Adaptation.HEAT, Adaptation.DRY), FlowerWish.suited(2.0, 0.0));
		assertEquals(List.of(Adaptation.COLD), FlowerWish.suited(0.0, 0.5));
		assertEquals(List.of(Adaptation.WET), FlowerWish.suited(0.8, 0.9));
		assertTrue(FlowerWish.suited(0.8, 0.4).isEmpty());
	}
}
