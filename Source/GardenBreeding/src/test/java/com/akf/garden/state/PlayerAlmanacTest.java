package com.akf.garden.state;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.genome.GenomeNotation;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 6章・10章：プレイヤーごとの図鑑の書き込み（初めてかどうか・数の上限・新しい順）。
 * 保存と読み戻しはゲーム内のテスト（{@code saved-data-codecs}）で見る。
 */
class PlayerAlmanacTest {
	private static final String RED = "tulip/red/normal/single/medium/plain/none";
	private static final String WHITE = "tulip/white/normal/single/medium/plain/none";

	private static PlayerAlmanac.Inspected inspected(long id, int day) {
		return new PlayerAlmanac.Inspected(id, "tulip", GenomeData.of(GenomeNotation.parseGenome("RYbD-SLlPn-111111")), day);
	}

	@Test
	void recordBloomKeepsTheFirstDayAndTheBestGeneration() {
		PlayerAlmanac a = new PlayerAlmanac();
		assertTrue(a.recordBloom(RED, 3, 2));
		assertFalse(a.recordBloom(RED, 5, 1));
		assertFalse(a.recordBloom(RED, 9, 4));
		assertEquals(new PlayerAlmanac.VarietyRecord(3, 3, 4), a.varieties().get(RED));
		assertTrue(a.recordBloom(WHITE, 10, 0));
		assertEquals(4, a.longestGeneration());
		assertEquals(List.of(RED, WHITE), List.copyOf(a.varieties().keySet()), "first found first");
	}

	@Test
	void namedLandRareGrownAndFlagsCountOnce() {
		PlayerAlmanac a = new PlayerAlmanac();
		assertTrue(a.addNamed("sunset", 2));
		assertFalse(a.addNamed("sunset", 8));
		assertEquals(PlayerAlmanac.NamedRecord.of(2), a.named().get("sunset"));
		assertTrue(a.addLand("minecraft:desert", 4));
		assertFalse(a.addLand("minecraft:desert", 6));
		assertEquals(4, a.land().get("minecraft:desert"));
		assertTrue(a.addRare("glow"));
		assertFalse(a.addRare("glow"));
		assertTrue(a.addGrown(12));
		assertFalse(a.addGrown(12));
		assertTrue(a.flag("first_seed"));
		assertFalse(a.flag("first_seed"));
	}

	@Test
	void namedKeepsTheBloomAndThePlace() {
		PlayerAlmanac a = new PlayerAlmanac();
		GlobalPos where = GlobalPos.of(Level.OVERWORLD, new BlockPos(120, 64, -30));
		assertTrue(a.addNamed("sunset", 3, RED, where));
		// 2回目は初めての記録を変えない
		assertFalse(a.addNamed("sunset", 9, WHITE, GlobalPos.of(Level.NETHER, BlockPos.ZERO)));
		assertEquals(new PlayerAlmanac.NamedRecord(3, RED, Optional.of(where)), a.named().get("sunset"));
	}

	@Test
	void namedReadsTheOldFormAndWritesTheNewOne() {
		// 0.1.0 までの図鑑は ID ごとに日の数だけ
		JsonObject old = JsonParser.parseString("{\"named\": {\"ak_garden:sunset\": 4}}").getAsJsonObject();
		PlayerAlmanac a = PlayerAlmanac.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
		assertEquals(PlayerAlmanac.NamedRecord.of(4), a.named().get("ak_garden:sunset"));
		// 新しい形で書き、読み戻せる
		a.addNamed("ak_garden:night_rose", 7, RED, GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3)));
		JsonElement saved = PlayerAlmanac.CODEC.encodeStart(JsonOps.INSTANCE, a).getOrThrow();
		PlayerAlmanac back = PlayerAlmanac.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
		assertEquals(a.named(), back.named());
		assertTrue(saved.getAsJsonObject().getAsJsonObject("named").get("ak_garden:sunset").isJsonObject(), "old records are written in the new form");
	}

	@Test
	void sportsAreNewestFirstAndCapped() {
		PlayerAlmanac a = new PlayerAlmanac();
		for (int day = 1; day <= PlayerAlmanac.MAX_SPORTS + 5; day++) a.addSport(RED, day);
		assertEquals(PlayerAlmanac.MAX_SPORTS, a.sports().size());
		assertEquals(PlayerAlmanac.MAX_SPORTS + 5, a.sports().getFirst().day());
		assertEquals(6, a.sports().getLast().day());
		// 同じ品種でも、咲くたびに残す
		a.addSport(RED, 100);
		assertEquals(100, a.sports().getFirst().day());
	}

	@Test
	void inspectedReplacesTheSamePlant() {
		PlayerAlmanac a = new PlayerAlmanac();
		a.addInspected(inspected(1L, 1));
		a.addInspected(inspected(2L, 2));
		a.addInspected(inspected(1L, 3));
		assertEquals(2, a.inspected().size());
		assertEquals(1L, a.inspected().getFirst().plantId());
		assertEquals(3, a.inspected().getFirst().day());
		assertEquals(2L, a.inspected().getLast().plantId());
		// 株の番号の無い記録は入れ替えない
		a.addInspected(inspected(0L, 4));
		a.addInspected(inspected(0L, 5));
		assertEquals(4, a.inspected().size());
	}

	@Test
	void inspectedIsCapped() {
		PlayerAlmanac a = new PlayerAlmanac();
		for (int i = 1; i <= PlayerAlmanac.MAX_INSPECTED + 3; i++) a.addInspected(inspected(i, i));
		assertEquals(PlayerAlmanac.MAX_INSPECTED, a.inspected().size());
		assertEquals(PlayerAlmanac.MAX_INSPECTED + 3, a.inspected().getFirst().plantId());
		assertEquals(4L, a.inspected().getLast().plantId());
	}

	@Test
	void diaryIsNewestFirstAndCapped() {
		PlayerAlmanac a = new PlayerAlmanac();
		for (int day = 1; day <= PlayerAlmanac.MAX_DIARY + 10; day++) a.addDiary(day, "first_bloom", "tulip", RED);
		assertEquals(PlayerAlmanac.MAX_DIARY, a.diary().size());
		PlayerAlmanac.DiaryEntry newest = a.diary().getFirst();
		assertEquals(PlayerAlmanac.MAX_DIARY + 10, newest.day());
		assertEquals(List.of("tulip", RED), newest.args());
		assertEquals(11, a.diary().getLast().day());
		a.addDiary(300, "start");
		assertEquals(List.of(), a.diary().getFirst().args());
	}

	@Test
	void clearEmptiesEverything() {
		PlayerAlmanac a = new PlayerAlmanac();
		a.recordBloom(RED, 1, 5);
		a.addNamed("sunset", 1);
		a.addLand("minecraft:desert", 1);
		a.addSport(RED, 1);
		a.addRare("rainbow");
		a.addGrown(1);
		a.addInspected(inspected(1L, 1));
		a.flag("first_seed");
		a.addDiary(1, "start");
		a.clear();
		assertTrue(a.varieties().isEmpty());
		assertTrue(a.named().isEmpty());
		assertTrue(a.land().isEmpty());
		assertTrue(a.sports().isEmpty());
		assertTrue(a.rare().isEmpty());
		assertTrue(a.grownRegistered().isEmpty());
		assertTrue(a.inspected().isEmpty());
		assertTrue(a.progress().isEmpty());
		assertTrue(a.diary().isEmpty());
		assertEquals(0, a.longestGeneration());
		// 消した後は、また「初めて」になる
		assertTrue(a.recordBloom(RED, 2, 0));
		assertTrue(a.addNamed("sunset", 2));
	}
}
