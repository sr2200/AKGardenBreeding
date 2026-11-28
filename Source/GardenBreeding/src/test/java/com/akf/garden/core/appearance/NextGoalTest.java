package com.akf.garden.core.appearance;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 6.6 の次のめあて。 */
class NextGoalTest {
	private static VarietyPattern p(String text) {
		return VarietyPattern.parse(text);
	}

	private static VarietyKey k(String text) {
		return VarietyKey.parse(text);
	}

	@Test
	void picksTheClosestByShare() {
		List<VarietyPattern> candidates = List.of(
				p("tulip/orange/*/double/large/*/*"),
				p("tulip/red/*/single/*/*/*"),
				p("rose/white/*/*/*/*/*"));
		List<VarietyKey> found = List.of(k("tulip/red/normal/single/small/plain/none"), k("tulip/orange/normal/single/large/plain/none"));
		NextGoal.Pick pick = NextGoal.choose(candidates, found);
		// 赤・一重は 2 / 2 で合う（橙・八重・大輪は 2 / 3）
		assertEquals(1, pick.index());
		assertEquals(2, pick.matched());
		assertEquals(2, pick.total());
		assertEquals(k("tulip/red/normal/single/small/plain/none"), pick.clue());
	}

	@Test
	void onlyStrainsWithFoundVarieties() {
		List<VarietyPattern> candidates = List.of(p("rose/white/*/*/*/*/*"));
		assertNull(NextGoal.choose(candidates, List.of(k("tulip/red/normal/single/small/plain/none"))));
		assertNull(NextGoal.choose(candidates, List.of()));
	}

	@Test
	void tieKeepsTheEarlierOneAndNoMatchHasNoClue() {
		List<VarietyPattern> candidates = List.of(p("daisy/yellow/*/*/*/*/*"), p("daisy/blue/*/*/*/*/*"));
		NextGoal.Pick pick = NextGoal.choose(candidates, List.of(k("daisy/white/normal/single/medium/plain/none")));
		assertEquals(0, pick.index());
		assertEquals(0, pick.matched());
		assertNull(pick.clue());
	}
}
