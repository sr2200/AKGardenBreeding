package com.akf.garden.state;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.8：登録品種の名前の決まり（前後の空白を除いて 1〜{@link RegistryState#MAX_NAME} 文字、制御文字と {@code §} なし）。
 * 名簿に入れる所はゲーム内のテスト（{@code registry-name-rules}）で見る。
 */
class RegistryNameTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void cleanStripsSpaces() {
		assertEquals("赤い星", RegistryState.clean("  赤い星\t"));
		assertEquals("赤い星", RegistryState.clean("　赤い星　"), "full-width spaces too");
		assertEquals("", RegistryState.clean(null));
		assertEquals("a b", RegistryState.clean(" a b "), "spaces inside stay");
	}

	@Test
	void lengthLimits() {
		assertFalse(RegistryState.validName(null));
		assertFalse(RegistryState.validName(""));
		assertFalse(RegistryState.validName("   "));
		assertTrue(RegistryState.validName("a"));
		assertTrue(RegistryState.validName("あ".repeat(RegistryState.MAX_NAME)));
		assertFalse(RegistryState.validName("あ".repeat(RegistryState.MAX_NAME + 1)));
		assertTrue(RegistryState.validName("  " + "a".repeat(RegistryState.MAX_NAME) + "  "), "outer spaces are not counted");
	}

	/** 文字数はコードポイントで数える（絵文字などの、2つの char でできた文字も1文字）。 */
	@Test
	void surrogatePairsCountAsOne() {
		String flower = "🌸"; // 🌸
		assertTrue(RegistryState.validName(flower.repeat(RegistryState.MAX_NAME)));
		assertFalse(RegistryState.validName(flower.repeat(RegistryState.MAX_NAME + 1)));
	}

	@Test
	void controlCharactersAreRejected() {
		assertFalse(RegistryState.validName("a\nb"));
		assertFalse(RegistryState.validName("a\u0000b"));
		assertFalse(RegistryState.validName("a\u007Fb"));
		assertFalse(RegistryState.validName("§c赤い星"), "the section sign is a formatting code");
		assertTrue(RegistryState.validName("赤い星 & 白い月"), "other signs are fine");
	}
}
