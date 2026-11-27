package com.akf.garden.core.show;

import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.goal.Goal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 7.5：お題のリボンの絵柄と色の選び方。 */
class ThemeEmblemTest {
	@Test
	void chosenEmblemWins() {
		assertEquals("moon", ThemeEmblem.of("moon", Goal.ANY.withForm(Form.DOUBLE), false));
		// 知らない名前は目標から選ぶ
		assertEquals("double", ThemeEmblem.of("rainbow_unicorn", Goal.ANY.withForm(Form.DOUBLE), false));
	}

	@Test
	void emblemFromTheGoal() {
		assertEquals("snow", ThemeEmblem.of(null, Goal.ANY.withColor("blue").withStrengthen(Adaptation.COLD, true), true));
		assertEquals("sun", ThemeEmblem.of(null, Goal.ANY.withStrengthen(Adaptation.DRY, true), false));
		assertEquals("drop", ThemeEmblem.of(null, Goal.ANY.withStrengthen(Adaptation.WET, true), false));
		assertEquals("moon", ThemeEmblem.of(null, Goal.ANY.withStrengthen(Adaptation.SHADE, true).withSize(Size.LARGE), false));
		assertEquals("leaf", ThemeEmblem.of(null, Goal.ANY.withColor("orange"), true));
		assertEquals("double", ThemeEmblem.of(null, Goal.ANY.withForm(Form.DOUBLE).withPattern(Pattern.PICOTEE), false));
		assertEquals("picotee", ThemeEmblem.of(null, Goal.ANY.withPattern(Pattern.PICOTEE), false));
		assertEquals("large", ThemeEmblem.of(null, Goal.ANY.withSize(Size.LARGE), false));
		assertEquals("small", ThemeEmblem.of(null, Goal.ANY.withSize(Size.SMALL), false));
		assertEquals("flower", ThemeEmblem.of(null, Goal.ANY.withColor("purple"), false));
		for (String e : new String[] {"flower", "snow", "leaf"}) assertTrue(ThemeEmblem.isKnown(e));
	}

	@Test
	void colorIsTheThemeColorAndStaysReadable() {
		ColorMap colors = ColorMap.DEFAULT;
		assertEquals(colors.rgb("red", Depth.DEEP), ThemeEmblem.color(Goal.ANY.withColor("red").withDepth(Depth.DEEP), colors));
		assertEquals(colors.rgb("blue", Depth.NORMAL), ThemeEmblem.color(Goal.ANY.withColor("blue"), colors));
		assertEquals(ThemeEmblem.NO_COLOR, ThemeEmblem.color(Goal.ANY.withForm(Form.DOUBLE), colors));
		// 白・淡い黄は白い丸の上で見えるように暗くする
		for (String c : new String[] {"white", "yellow"}) {
			int rgb = ThemeEmblem.color(Goal.ANY.withColor(c).withDepth(Depth.PALE), colors);
			int light = (((rgb >> 16) & 0xFF) * 299 + ((rgb >> 8) & 0xFF) * 587 + (rgb & 0xFF) * 114) / 1000;
			assertTrue(light <= ThemeEmblem.TOO_LIGHT, c + " " + Integer.toHexString(rgb));
		}
	}
}
