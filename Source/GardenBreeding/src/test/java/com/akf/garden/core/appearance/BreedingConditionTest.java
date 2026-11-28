package com.akf.garden.core.appearance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.4.3 の名前付き品種の育ての条件。 */
class BreedingConditionTest {
	@Test
	void wildFlowerDoesNotCount() {
		BreedingCondition first = new BreedingCondition(2, 3, false);
		// 掘った野生の花：花の血 1 種類・0 世代
		assertFalse(first.test(new BreedingCondition.Plant(1, 0, true)));
		assertTrue(first.test(new BreedingCondition.Plant(2, 3, false)));
		assertFalse(first.test(new BreedingCondition.Plant(2, 2, false)));
	}

	@Test
	void pureIsNeededWhenAsked() {
		BreedingCondition second = new BreedingCondition(2, 5, true);
		assertFalse(second.test(new BreedingCondition.Plant(3, 8, false)));
		assertTrue(second.test(new BreedingCondition.Plant(3, 8, true)));
	}

	@Test
	void missingKeepsOnlyWhatIsShort() {
		BreedingCondition third = new BreedingCondition(3, 5, true);
		assertEquals(new BreedingCondition(0, 5, true), third.missing(new BreedingCondition.Plant(3, 4, false)));
		assertTrue(third.missing(new BreedingCondition.Plant(3, 5, true)).isEmpty());
		assertTrue(BreedingCondition.NONE.isEmpty());
		assertTrue(BreedingCondition.NONE.test(new BreedingCondition.Plant(0, 0, false)));
	}
}
