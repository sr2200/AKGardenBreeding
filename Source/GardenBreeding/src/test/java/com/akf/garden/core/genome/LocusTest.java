package com.akf.garden.core.genome;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.2・10章：遺伝子の場所の名前と並び。保存したデータ（遺伝子の文字・ID）が読めなくならないように、名前と順番を固定する。
 * ここが落ちたら、古いワールドのデータを読めるか（{@code genome} の {@code format}）を先に考える。
 */
class LocusTest {
	@Test
	void idsAndOrderArePinned() {
		List<String> ids = Arrays.stream(Locus.values()).map(Locus::id).toList();
		assertEquals(List.of("red", "yellow", "blue", "depth", "form", "size1", "size2", "pattern", "special",
				"heat", "cold", "dry", "wet", "shade", "hardiness"), ids);
		assertEquals(15, Locus.COUNT);
		assertEquals(List.of("color", "shape", "adapt"), Arrays.stream(ChromosomeType.values()).map(ChromosomeType::id).toList());
	}

	@Test
	void byIdFindsEveryLocus() {
		for (Locus locus : Locus.values()) assertSame(locus, Locus.byId(locus.id()));
		assertNull(Locus.byId("RED"));
		assertNull(Locus.byId("size"));
		assertNull(Locus.byId(""));
	}

	@Test
	void chromosomesAreContiguous() {
		int next = 0;
		for (ChromosomeType type : ChromosomeType.values()) {
			assertEquals(next, type.start(), type.id());
			for (int i = 0; i < type.length(); i++) {
				Locus locus = type.loci().get(i);
				assertEquals(next + i, locus.ordinal());
				assertEquals(i, locus.index());
				assertSame(type, locus.chromosome());
			}
			next += type.length();
		}
		assertEquals(Locus.COUNT, next);
		assertThrows(UnsupportedOperationException.class, () -> ChromosomeType.COLOR.loci().add(Locus.HEAT));
	}

	@Test
	void appearanceMeansNotAdaptation() {
		for (Locus locus : Locus.values()) {
			assertEquals(locus.chromosome() != ChromosomeType.ADAPT, locus.isAppearance(), locus.id());
		}
	}

	@Test
	void geneKindsMatchTheDesign() {
		for (Locus locus : ChromosomeType.COLOR.loci()) assertEquals(GeneKind.BINARY, locus.kind());
		assertEquals(GeneKind.SPECIAL, Locus.SPECIAL.kind());
		for (Locus locus : ChromosomeType.ADAPT.loci()) assertEquals(GeneKind.LEVEL, locus.kind());
		assertEquals(1, GeneKind.BINARY.maxValue());
		assertEquals(2, GeneKind.SPECIAL.maxValue());
		assertEquals(3, GeneKind.LEVEL.maxValue());
		assertTrue(GeneKind.LEVEL.isValid(0));
		assertTrue(GeneKind.LEVEL.isValid(3));
		assertFalse(GeneKind.LEVEL.isValid(4));
		assertFalse(GeneKind.BINARY.isValid(-1));
	}

	@Test
	void everySymbolParsesBack() {
		for (Locus locus : Locus.values()) {
			for (int v = 0; v <= locus.kind().maxValue(); v++) {
				String symbol = locus.symbol(v);
				assertNotNull(symbol, locus.id() + " " + v);
				assertEquals(v, locus.parseSymbol(symbol), locus.id() + " " + symbol);
			}
		}
	}

	@Test
	void symbolsMatchTheNotation() {
		assertEquals("R", Locus.RED.symbol(1));
		assertEquals("r", Locus.RED.symbol(0));
		// 大きさの2か所は同じ記号
		assertEquals("L", Locus.SIZE1.symbol(1));
		assertEquals("L", Locus.SIZE2.symbol(1));
		assertEquals("n", Locus.SPECIAL.symbol(Locus.SPECIAL_NONE));
		assertEquals("G", Locus.SPECIAL.symbol(Locus.SPECIAL_RAINBOW));
		assertEquals("Lu", Locus.SPECIAL.symbol(Locus.SPECIAL_GLOW));
		assertEquals("2", Locus.SHADE.symbol(2));
	}

	@Test
	void unknownSymbolsAreRejected() {
		assertEquals(-1, Locus.RED.parseSymbol("Y"));
		assertEquals(-1, Locus.RED.parseSymbol(""));
		assertEquals(-1, Locus.SPECIAL.parseSymbol("g"));
		assertEquals(-1, Locus.SPECIAL.parseSymbol("L"));
		assertEquals(-1, Locus.HEAT.parseSymbol("4"));
		assertEquals(-1, Locus.HEAT.parseSymbol("12"));
		assertEquals(-1, Locus.HEAT.parseSymbol("a"));
		assertEquals(-1, Locus.HEAT.parseSymbol(""));
	}
}
