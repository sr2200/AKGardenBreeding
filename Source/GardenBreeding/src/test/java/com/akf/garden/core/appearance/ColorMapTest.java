package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 9.5：色の表を既定の表に上書きする。 */
class ColorMapTest {
	@Test
	void toBuilderKeepsTheTable() {
		ColorMap copy = ColorMap.DEFAULT.toBuilder().build();
		for (int i = 0; i < 8; i++) assertEquals(ColorMap.DEFAULT.colorOf(i), copy.colorOf(i));
		for (String c : ColorMap.DEFAULT.colors()) {
			for (Depth d : Depth.values()) assertEquals(ColorMap.DEFAULT.rgb(c, d), copy.rgb(c, d));
		}
	}

	@Test
	void overrideOneCombination() {
		ColorMap map = ColorMap.DEFAULT.toBuilder().color(Phenotype.RED | Phenotype.BLUE, "violet", 0xDCC4F0, 0x8A5CD6, 0x4B2A8C).build();
		assertEquals("violet", map.colorOf(Phenotype.RED | Phenotype.BLUE));
		assertEquals(0x8A5CD6, map.rgb("violet", Depth.NORMAL));
		// 使われなくなった名前は表から消え、ほかの組み合わせはそのまま
		assertEquals(-1, map.pigmentsOf("purple"));
		assertEquals(ColorMap.FALLBACK_RGB, map.rgb("purple", Depth.NORMAL));
		assertEquals("red", map.colorOf(Phenotype.RED));
		List<String> names = new ArrayList<>();
		map.colors().forEach(names::add);
		assertEquals(8, names.size());
		assertTrue(names.contains("violet"));
		assertArrayEquals(new int[] {0xDCC4F0, 0x8A5CD6, 0x4B2A8C}, map.rgbOf("violet"));
	}
}
