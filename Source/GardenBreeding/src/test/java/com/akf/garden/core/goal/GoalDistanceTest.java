package com.akf.garden.core.goal;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.9：目標への近さ。 */
class GoalDistanceTest {
	private static int closeness(Goal goal, String genome) {
		Genome g = GenomeNotation.parseGenome(genome);
		return GoalDistance.closeness(goal, g, ColorMap.DEFAULT);
	}

	@Test
	void blankGoalIsFull() {
		assertEquals(100, closeness(Goal.ANY, "rybd-sllpn-000000"));
		assertTrue(Goal.ANY.isEmpty());
	}

	@Test
	void color() {
		Goal red = Goal.ANY.withColor("red");
		assertEquals(100, closeness(red, "RybD-SLlPn-000000"));
		// 赤は合っているが Rr（固まっていない）
		assertEquals(80, closeness(red, "RybD-SLlPn-000000/rybD-SLlPn-000000"));
		// 橙（赤＋黄）：色素が1つ違う
		assertEquals(50, closeness(red, "RYbD-SLlPn-000000"));
		// 緑（黄＋青）：3つ違う
		assertEquals(0, closeness(red, "rYBD-SLlPn-000000"));
		assertEquals(0, closeness(Goal.ANY.withColor("no_such_color"), "RybD-SLlPn-000000"));
	}

	@Test
	void depthAndSize() {
		Goal deep = Goal.ANY.withDepth(Depth.DEEP);
		assertEquals(100, closeness(deep, "RybD-SLlPn-000000"));
		assertEquals(50, closeness(deep, "RybD-SLlPn-000000/Rybd-SLlPn-000000"));
		assertEquals(0, closeness(deep, "Rybd-SLlPn-000000"));
		Goal normal = Goal.ANY.withDepth(Depth.NORMAL);
		assertEquals(100, closeness(normal, "RybD-SLlPn-000000/Rybd-SLlPn-000000"));

		Goal large = Goal.ANY.withSize(Size.LARGE);
		assertEquals(100, closeness(large, "RybD-SLLPn-000000"));
		assertEquals(80, closeness(large, "RybD-SLLPn-000000/RybD-SLlPn-000000"));
		assertEquals(50, closeness(large, "RybD-SLlPn-000000"));
		assertEquals(0, closeness(large, "RybD-SllPn-000000"));
	}

	@Test
	void formPatternAndAverage() {
		Goal goal = Goal.ANY.withForm(Form.DOUBLE).withPattern(Pattern.PICOTEE);
		assertEquals(100, closeness(goal, "RybD-sLlpn-000000"));
		assertEquals(50, closeness(goal, "RybD-sLlPn-000000"));
		assertEquals(0, closeness(goal, "RybD-SLlPn-000000"));
		// 一重が合っていても Ss なら 0.8
		assertEquals(80, closeness(Goal.ANY.withForm(Form.SINGLE), "RybD-SLlPn-000000/RybD-sLlPn-000000"));
	}

	@Test
	void strengthen() {
		Goal cold = Goal.ANY.withStrengthen(Adaptation.COLD, true);
		assertEquals(100, closeness(cold, "RybD-SLlPn-022000"));
		assertEquals(50, closeness(cold, "RybD-SLlPn-011000"));
		assertEquals(0, closeness(cold, "RybD-SLlPn-000000"));
		assertTrue(cold.withStrengthen(Adaptation.COLD, false).isEmpty());
		assertEquals(2, cold.withStrengthen(Adaptation.HEAT, true).itemCount());
	}
}
