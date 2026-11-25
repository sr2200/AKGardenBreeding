package com.akf.garden.core.appearance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.3.1：切り花の色にいちばん近い染料の色を選ぶ。 */
class NearestColorTest {
	@Test
	void picksTheClosest() {
		int[] palette = {0xF9FFFE, 0xB02E26, 0xFED83D, 0x3C44AA};
		assertEquals(1, NearestColor.nearest(0xD03030, palette));
		assertEquals(2, NearestColor.nearest(0xF0D020, palette));
		assertEquals(3, NearestColor.nearest(0x3050C0, palette));
		assertEquals(0, NearestColor.nearest(0xF0F0F0, palette));
	}

	@Test
	void sameDistanceTakesTheFirst() {
		assertEquals(0, NearestColor.nearest(0x808080, new int[] {0x808080, 0x808080}));
		assertThrows(IllegalArgumentException.class, () -> NearestColor.nearest(0, new int[0]));
	}
}
