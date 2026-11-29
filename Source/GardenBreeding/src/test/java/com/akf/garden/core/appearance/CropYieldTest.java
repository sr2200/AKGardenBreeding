package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Size;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.8：品種の作物の早生・収量・種の数。 */
class CropYieldTest {
	private static final int[] CARROT = {2, 3, 5};

	@Test
	void yieldFollowsTheLargeGenes() {
		assertEquals(2, CropYield.produce(CARROT, CropYield.look("RYbD-SllPn-000001").size()));
		assertEquals(3, CropYield.produce(CARROT, CropYield.look("RYbD-SLlPn-000001").size()));
		assertEquals(5, CropYield.produce(CARROT, CropYield.look("RYbD-SLLPn-000001").size()));
	}

	@Test
	void fitnessShiftedSizeChangesTheYield() {
		assertEquals(5, CropYield.produce(CARROT, Size.MEDIUM.shifted(1)));
		assertEquals(2, CropYield.produce(CARROT, Size.MEDIUM.shifted(-1)));
	}

	@Test
	void earlyIsDoubleRecessive() {
		assertFalse(CropYield.isEarly(CropYield.look("rYbD-SLlPn-000001").form()));
		assertFalse(CropYield.isEarly(CropYield.look("rYbD-SLlPn-000001/rYbD-sLlPn-000001").form()));
		assertTrue(CropYield.isEarly(CropYield.look("rYbD-sLlPn-000001").form()));
	}

	@Test
	void manySeedsAddsOne() {
		assertEquals(1, CropYield.extraSeeds(CropYield.look("rYbD-SLlPn-000001").pattern()));
		assertEquals(2, CropYield.extraSeeds(CropYield.look("rYbD-SLlpn-000001").pattern()));
	}

	@Test
	void badTableIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> CropYield.produce(new int[] {1, 2}, Size.SMALL));
	}
}
