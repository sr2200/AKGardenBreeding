package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.3.1：切り花の色と濃さから染料を決める。表に無い色はいちばん近い色。 */
class DyeMatchTest {
	private static final String[] NAMES = {"white", "red", "blue"};
	private static final int[] COLORS = {0xF9FFFE, 0xB02E26, 0x3C44AA};

	@Test
	void tableDecides() {
		assertEquals("blue", DyeMatch.dyeOf("blue", Depth.NORMAL, 0x4A7FD9, NAMES, COLORS));
		assertEquals("light_blue", DyeMatch.dyeOf("blue", Depth.PALE, 0xA9C8F2, NAMES, COLORS));
		assertEquals("pink", DyeMatch.dyeOf("red", Depth.PALE, 0xF4A6A6, NAMES, COLORS));
		assertEquals("purple", DyeMatch.dyeOf("purple", Depth.DEEP, 0x5E2287, NAMES, COLORS));
	}

	@Test
	void everyColorHasADye() {
		for (String color : ColorMap.DEFAULT.colors()) {
			for (Depth depth : Depth.values()) assertNotNull(DyeMatch.dyeOf(color, depth, 0, NAMES, COLORS));
		}
	}

	@Test
	void unknownColorTakesTheNearest() {
		assertEquals("red", DyeMatch.dyeOf("crimson", Depth.NORMAL, 0xC02020, NAMES, COLORS));
	}
}
