package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Special;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 5.4・4.4.3：まれな遺伝子の色と、特別な条件。 */
class SpecialTintTest {
	@Test
	void plainFlowersKeepTheirColor() {
		assertEquals(0xE03C3C, SpecialTint.apply(0xE03C3C, Special.NONE, 0.3f));
	}

	@Test
	void glowIsBrighter() {
		int glow = SpecialTint.glow(0x404040);
		assertTrue((glow & 0xFF) > 0x40, Integer.toHexString(glow));
		assertEquals(0xFFFFFF, SpecialTint.glow(0xFFFFFF));
	}

	@Test
	void rainbowShiftsTheHue() {
		int red = 0xE03C3C;
		int shifted = SpecialTint.rainbow(red, 1f / 3f);
		// 1/3 回すと緑が強くなる
		assertTrue((shifted >> 8 & 0xFF) > (shifted >> 16 & 0xFF), Integer.toHexString(shifted));
		// 白にも色が付く
		int white = SpecialTint.rainbow(0xFFFFFF, 0f);
		assertNotEquals(0xFFFFFF, white);
	}

	@Test
	void shiftDependsOnlyOnPosition() {
		assertEquals(SpecialTint.shiftOf(12345L), SpecialTint.shiftOf(12345L));
		float a = SpecialTint.shiftOf(1L), b = SpecialTint.shiftOf(2L);
		assertNotEquals(a, b);
		assertTrue(a >= 0 && a < 1 && b >= 0 && b < 1);
	}

	@Test
	void conditions() {
		VarietyCondition moon = new VarietyCondition("night", true, false, false, false, null);
		VarietyCondition.Facts fullMoonNight = new VarietyCondition.Facts(true, true, false, false, false, "minecraft:plains");
		VarietyCondition.Facts day = new VarietyCondition.Facts(false, false, false, false, false, "minecraft:plains");
		assertTrue(moon.test(fullMoonNight));
		assertFalse(moon.test(day));
		assertFalse(moon.test(new VarietyCondition.Facts(true, false, false, false, false, "minecraft:plains")));
		VarietyCondition cherry = new VarietyCondition(null, false, false, false, false, "minecraft:cherry_grove");
		assertFalse(cherry.test(day));
		assertTrue(cherry.test(new VarietyCondition.Facts(false, false, false, false, false, "minecraft:cherry_grove")));
		assertTrue(VarietyCondition.NONE.isEmpty());
		assertTrue(VarietyCondition.NONE.test(day));
		assertThrows(IllegalArgumentException.class, () -> new VarietyCondition("dusk", false, false, false, false, null));
	}
}
