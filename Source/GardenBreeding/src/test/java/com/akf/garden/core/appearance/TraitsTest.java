package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.2.1・5.2.3・9.2：見た目の形質の名前と、見た目のキー・名前付き品種の条件。
 * 名前は切り花の {@code ak_garden:variety}・データパック・Trade Expansion の商品に書かれるので、変えると古いデータが合わなくなる。
 */
class TraitsTest {
	private static <E extends Enum<E>> void pinned(E[] values, Function<E, String> id, Function<String, E> byId, String... expected) {
		assertEquals(List.of(expected), Arrays.stream(values).map(id).toList());
		for (E v : values) assertSame(v, byId.apply(id.apply(v)));
		assertNull(byId.apply("unknown"));
		assertNull(byId.apply(expected[0].toUpperCase()));
	}

	@Test
	void traitIdsArePinned() {
		pinned(Depth.values(), Depth::id, Depth::byId, "pale", "normal", "deep");
		pinned(Form.values(), Form::id, Form::byId, "single", "double");
		pinned(Size.values(), Size::id, Size::byId, "small", "medium", "large");
		pinned(Pattern.values(), Pattern::id, Pattern::byId, "plain", "picotee");
		pinned(Special.values(), Special::id, Special::byId, "none", "rainbow", "glow", "rainbow_glow");
	}

	@Test
	void sizeFromLargeGenes() {
		assertEquals(Size.SMALL, Size.ofCount(0));
		assertEquals(Size.SMALL, Size.ofCount(1));
		assertEquals(Size.MEDIUM, Size.ofCount(2));
		assertEquals(Size.LARGE, Size.ofCount(3));
		assertEquals(Size.LARGE, Size.ofCount(4));
	}

	@Test
	void sizeShiftStaysInRange() {
		assertEquals(Size.LARGE, Size.MEDIUM.shifted(1));
		assertEquals(Size.SMALL, Size.MEDIUM.shifted(-1));
		assertEquals(Size.LARGE, Size.LARGE.shifted(1));
		assertEquals(Size.SMALL, Size.SMALL.shifted(-5));
		assertEquals(Size.MEDIUM, Size.MEDIUM.shifted(0));
	}

	@Test
	void specialFromFlags() {
		assertEquals(Special.NONE, Special.of(false, false));
		assertEquals(Special.RAINBOW, Special.of(true, false));
		assertEquals(Special.GLOW, Special.of(false, true));
		assertEquals(Special.RAINBOW_GLOW, Special.of(true, true));
		for (Special s : Special.values()) assertSame(s, Special.of(s.rainbow(), s.glow()));
	}

	@Test
	void varietyKeyRoundTripsForEveryTrait() {
		for (Depth d : Depth.values()) {
			for (Form f : Form.values()) {
				for (Size s : Size.values()) {
					for (Pattern p : Pattern.values()) {
						for (Special sp : Special.values()) {
							VarietyKey key = new VarietyKey("night_rose", "blue", d, f, s, p, sp);
							assertEquals(key, VarietyKey.parse(key.toString()));
						}
					}
				}
			}
		}
	}

	@Test
	void varietyKeyRejectsBadParts() {
		assertThrows(IllegalArgumentException.class, () -> new VarietyKey("Tulip", "red", Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE));
		assertThrows(IllegalArgumentException.class, () -> new VarietyKey("tulip", "", Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE));
		assertThrows(IllegalArgumentException.class, () -> new VarietyKey("tulip", "red", null, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE));
		assertThrows(IllegalArgumentException.class, () -> new VarietyKey(null, "red", Depth.NORMAL, Form.SINGLE, Size.MEDIUM, Pattern.PLAIN, Special.NONE));
		assertNull(VarietyKey.parse(null));
		assertNull(VarietyKey.parse(""));
		assertNull(VarietyKey.parse("tulip/red/normal/single/medium/plain/none/extra"));
		assertNull(VarietyKey.parse("tulip//normal/single/medium/plain/none"));
		assertNull(VarietyKey.parse("tulip/red/normal/single/medium/plain/"));
		assertNull(VarietyKey.parse("tulip/red/normal/single/huge/plain/none"));
		assertNull(VarietyKey.parse("tulip/Red/normal/single/medium/plain/none"));
	}

	@Test
	void conditionTimeOfDay() {
		VarietyCondition day = new VarietyCondition("day", false, false, false, false, null);
		VarietyCondition.Facts noon = facts(false, false, false, false, false, "minecraft:plains");
		VarietyCondition.Facts night = facts(true, false, false, false, false, "minecraft:plains");
		assertTrue(day.test(noon));
		assertFalse(day.test(night));
		assertFalse(day.isEmpty());
	}

	@Test
	void conditionWeatherAndPlace() {
		VarietyCondition.Facts dry = facts(false, false, false, false, false, "minecraft:plains");
		VarietyCondition.Facts all = facts(true, true, true, true, true, "minecraft:snowy_plains");
		VarietyCondition rain = new VarietyCondition(null, false, true, false, false, null);
		VarietyCondition snowy = new VarietyCondition(null, false, false, true, false, null);
		VarietyCondition greenhouse = new VarietyCondition(null, false, false, false, true, null);
		for (VarietyCondition c : List.of(rain, snowy, greenhouse)) {
			assertFalse(c.test(dry), c.toString());
			assertTrue(c.test(all), c.toString());
			assertFalse(c.isEmpty());
		}
		// 全部そろえた条件は、1つでも欠けると咲かない
		VarietyCondition every = new VarietyCondition("night", true, true, true, true, "minecraft:snowy_plains");
		assertTrue(every.test(all));
		assertFalse(every.test(facts(true, true, true, true, false, "minecraft:snowy_plains")));
		assertFalse(every.test(facts(true, true, true, true, true, "minecraft:plains")));
	}

	@Test
	void fullMoonNeedsNight() {
		VarietyCondition moon = new VarietyCondition(null, true, false, false, false, null);
		assertTrue(moon.test(facts(true, true, false, false, false, "minecraft:plains")));
		// 夜でない時の「満月」は数えない
		assertFalse(moon.test(facts(false, true, false, false, false, "minecraft:plains")));
	}

	@Test
	void blankBiomeMeansAny() {
		VarietyCondition blank = new VarietyCondition(null, false, false, false, false, "  ");
		assertNull(blank.biome());
		assertTrue(blank.isEmpty());
		assertEquals(VarietyCondition.NONE, blank);
	}

	private static VarietyCondition.Facts facts(boolean night, boolean fullMoon, boolean raining, boolean snowy, boolean greenhouse, String biome) {
		return new VarietyCondition.Facts(night, fullMoon, raining, snowy, greenhouse, biome);
	}
}
