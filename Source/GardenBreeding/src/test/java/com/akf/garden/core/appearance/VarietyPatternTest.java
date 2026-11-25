package com.akf.garden.core.appearance;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 6.4・9.2：名前付き品種の見た目の型（* を使える見た目のキー）とヒント。 */
class VarietyPatternTest {
	private static VarietyKey key(String text) {
		return VarietyKey.parse(text);
	}

	@Test
	void parseAndMatch() {
		VarietyPattern sunset = VarietyPattern.parse("tulip/orange/*/double/large/*/*");
		assertNotNull(sunset);
		assertEquals("tulip/orange/*/double/large/*/*", sunset.toString());
		assertTrue(sunset.matches(key("tulip/orange/deep/double/large/plain/none")));
		assertTrue(sunset.matches(key("tulip/orange/pale/double/large/picotee/glow")));
		assertFalse(sunset.matches(key("tulip/orange/deep/single/large/plain/none")));
		assertFalse(sunset.matches(key("rose/orange/deep/double/large/plain/none")));
		assertEquals(3, sunset.specificity());
	}

	@Test
	void badPatterns() {
		assertNull(VarietyPattern.parse("*/orange/*/double/large/*/*"));
		assertNull(VarietyPattern.parse("tulip/orange/very/double/large/*/*"));
		assertNull(VarietyPattern.parse("tulip/orange/*/double"));
		assertNull(VarietyPattern.parse(null));
	}

	@Test
	void hintsGrowWithTheAlmanac() {
		VarietyPattern p = VarietyPattern.parse("tulip/orange/deep/double/large/picotee/*");
		assertEquals(2, VarietyPattern.hintCount(0));
		assertEquals(3, VarietyPattern.hintCount(4));
		List<VarietyPattern.Hint> two = p.hint(2);
		assertEquals(List.of(new VarietyPattern.Hint(VarietyPattern.COLOR, "orange"), new VarietyPattern.Hint(VarietyPattern.FORM, "double")), two);
		// 色・形・大きさ・濃さ・模様の順
		assertEquals(VarietyPattern.SIZE, p.hint(3).get(2).part());
		assertEquals(VarietyPattern.DEPTH, p.hint(4).get(3).part());
		assertEquals(5, p.hint(VarietyPattern.PARTS).size());
	}

	@Test
	void exampleFillsTheGaps() {
		VarietyPattern p = VarietyPattern.parse("tulip/*/*/double/*/*/glow");
		VarietyKey example = p.example("white");
		assertEquals("tulip/white/normal/double/medium/plain/glow", example.toString());
		assertTrue(p.matches(example));
	}
}
