package com.akf.garden.core.goal;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 4.9：目標の札の項目の数え方・書き換え・強めたい適応の並び。 */
class GoalTest {
	@Test
	void blankColorMeansAny() {
		Goal goal = new Goal("  ", null, null, null, null, null);
		assertNull(goal.color());
		assertTrue(goal.strengthen().isEmpty());
		assertTrue(goal.isEmpty());
		assertEquals(Goal.ANY, goal);
		assertEquals(0, goal.itemCount());
	}

	@Test
	void itemCountCountsEveryWrittenItem() {
		Goal goal = Goal.ANY.withColor("red").withDepth(Depth.DEEP).withForm(Form.DOUBLE).withSize(Size.LARGE).withPattern(Pattern.PICOTEE)
				.withStrengthen(Adaptation.COLD, true).withStrengthen(Adaptation.WET, true);
		assertEquals(7, goal.itemCount());
		assertFalse(goal.isEmpty());
		assertEquals("red", goal.color());
		assertEquals(Depth.DEEP, goal.depth());
		assertEquals(Form.DOUBLE, goal.form());
		assertEquals(Size.LARGE, goal.size());
		assertEquals(Pattern.PICOTEE, goal.pattern());
	}

	@Test
	void withKeepsTheOtherItems() {
		Goal goal = Goal.ANY.withColor("blue").withStrengthen(Adaptation.SHADE, true);
		Goal changed = goal.withSize(Size.SMALL).withColor(null);
		assertNull(changed.color());
		assertEquals(Size.SMALL, changed.size());
		assertEquals(Set.of(Adaptation.SHADE), changed.strengthen());
		// 元の札は変わらない
		assertEquals("blue", goal.color());
		assertNull(goal.size());
	}

	@Test
	void strengthenToggles() {
		Goal on = Goal.ANY.withStrengthen(Adaptation.HEAT, true).withStrengthen(Adaptation.HEAT, true);
		assertEquals(1, on.itemCount());
		Goal off = on.withStrengthen(Adaptation.HEAT, false);
		assertTrue(off.isEmpty());
		assertEquals(Goal.ANY, off);
		// 入っていないものを外しても変わらない
		assertEquals(Goal.ANY, Goal.ANY.withStrengthen(Adaptation.DRY, false));
	}

	@Test
	void strengthenIsInDeclarationOrderAndCopied() {
		Set<Adaptation> set = new HashSet<>(List.of(Adaptation.SHADE, Adaptation.HEAT, Adaptation.WET));
		Goal goal = new Goal(null, null, null, null, null, set);
		set.clear();
		assertEquals(3, goal.strengthen().size(), "strengthen must be copied");
		assertEquals(List.of(Adaptation.HEAT, Adaptation.WET, Adaptation.SHADE), goal.strengthenInOrder());
		assertThrows(UnsupportedOperationException.class, () -> goal.strengthen().add(Adaptation.COLD));
		assertEquals(List.of(), Goal.ANY.strengthenInOrder());
	}

	@Test
	void equalGoalsAreEqualWhateverTheOrder() {
		Goal a = Goal.ANY.withStrengthen(Adaptation.COLD, true).withStrengthen(Adaptation.DRY, true);
		Goal b = Goal.ANY.withStrengthen(Adaptation.DRY, true).withStrengthen(Adaptation.COLD, true);
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
	}
}
