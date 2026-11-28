package com.akf.garden.breeding;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.block.FlowerStage;
import com.akf.garden.core.fitness.CatchUp;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.state.ClockState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 花の時刻と、離れている間・寝ている間の育ち（設計書 5.1.6）。
 * <ul>
 *   <li>花の時刻 ＝ ゲームの時刻 ＋ ベッドで飛ばした時間の累計（{@link ClockState}）</li>
 *   <li>品種の花のブロックエンティティが読み込まれたら、次のティックから順に、最後に育ちを見た時刻（{@code grown_at}）からの分だけ追いつく</li>
 *   <li>ベッドで夜を飛ばしたら、読み込まれている花を、飛ばした分だけ追いつかせる</li>
 * </ul>
 * 夜を飛ばしたことは、ワールドのティックの始めに寝ている人がいて、終わりまでにその次元の時計が進んだことで知る
 * （26.3 では、寝て起きる時に {@code ServerLevel.tick} の中で時計を {@code WAKE_UP_FROM_SLEEP} の印まで進める。
 * ふだんの時計の進みはサーバーのティックの方で、ワールドのティックの中では進まない。2026-11-28 に jar で確かめた）。
 */
public final class FlowerClock {
	/** 1ティックに追いつかせる花のいちばん多い数（読み込んだ時の重さを散らす）。 */
	private static final int PER_TICK = 128;

	/** 読み込まれている品種の花（次元ごと）。 */
	private static final Map<ServerLevel, Set<BreedFlowerBlockEntity>> LOADED = new HashMap<>();
	/** 読み込まれて、まだ追いついていない花（次元ごと。読み込まれた順）。 */
	private static final Map<ServerLevel, Set<BreedFlowerBlockEntity>> PENDING = new HashMap<>();
	/** ワールドのティックの始めに寝ている人がいた次元と、その時の時計。 */
	private static final Map<ServerLevel, Long> CLOCK_BEFORE = new HashMap<>();

	private FlowerClock() {
	}

	public static void init() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, level) -> {
			if (be instanceof BreedFlowerBlockEntity flower) {
				loaded(level).add(flower);
				pending(level).add(flower);
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, level) -> {
			if (be instanceof BreedFlowerBlockEntity flower) {
				loaded(level).remove(flower);
				pending(level).remove(flower);
			}
		});
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			boolean sleeping = false;
			for (Player p : level.players()) {
				if (p.isSleeping()) {
					sleeping = true;
					break;
				}
			}
			if (sleeping) CLOCK_BEFORE.put(level, level.getDefaultClockTime());
			else CLOCK_BEFORE.remove(level);
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			Long before = CLOCK_BEFORE.remove(level);
			if (before != null) {
				long skipped = level.getDefaultClockTime() - before;
				if (skipped > 0) slept(level.getServer(), skipped);
			}
			catchUpPending(level);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LOADED.clear();
			PENDING.clear();
			CLOCK_BEFORE.clear();
		});
	}

	private static Set<BreedFlowerBlockEntity> loaded(ServerLevel level) {
		return LOADED.computeIfAbsent(level, l -> Collections.newSetFromMap(new IdentityHashMap<>()));
	}

	/** ブロックエンティティは equals を上書きしないので、同じものかどうかで比べる。 */
	private static Set<BreedFlowerBlockEntity> pending(ServerLevel level) {
		return PENDING.computeIfAbsent(level, l -> new LinkedHashSet<>());
	}

	/** 今の花の時刻（ゲームの時刻 ＋ ベッドで飛ばした時間の累計）。 */
	public static long now(ServerLevel level) {
		return level.getGameTime() + ClockState.get(level.getServer()).skipped();
	}

	/** ベッドで夜を飛ばした：累計に足し、読み込まれている花を飛ばした分だけ育てる（寝ている間に育つ設定の時だけ）。 */
	public static void slept(MinecraftServer server, long skipped) {
		if (!GardenRules.SLEEP_GROWTH || skipped <= 0) return;
		ClockState.get(server).addSkipped(skipped);
		for (ServerLevel level : server.getAllLevels()) {
			Set<BreedFlowerBlockEntity> set = loaded(level);
			Set<BreedFlowerBlockEntity> waiting = pending(level);
			for (BreedFlowerBlockEntity flower : new ArrayList<>(set)) {
				if (flower.isRemoved() || flower.getLevel() != level) {
					set.remove(flower);
					continue;
				}
				// まだ追いついていない花は、あとで飛ばした分も含めて追いつく
				if (waiting.contains(flower)) continue;
				catchUp(level, flower, skipped, true);
			}
		}
	}

	/** 読み込まれた花を、周りの環境が読めるようになったものから追いつかせる。 */
	private static void catchUpPending(ServerLevel level) {
		Set<BreedFlowerBlockEntity> queue = PENDING.get(level);
		if (queue == null || queue.isEmpty()) return;
		int range = Math.max(GardenRules.WATER_RANGE, GardenRules.GREENHOUSE_RANGE) + 1;
		// 先に今回の分を列から取り出してから育てる。育てる間に環境を読むと、となりのチャンクが読み込まれて
		// その花が列に足されるので、列を回しながら育てると ConcurrentModificationException になる（0.0.23 で落ちた）
		List<BreedFlowerBlockEntity> ready = new ArrayList<>();
		for (Iterator<BreedFlowerBlockEntity> it = queue.iterator(); it.hasNext() && ready.size() < PER_TICK; ) {
			BreedFlowerBlockEntity flower = it.next();
			if (flower.isRemoved() || flower.getLevel() != level) {
				it.remove();
				continue;
			}
			BlockPos pos = flower.getBlockPos();
			// 周りのチャンクがまだ無い時は、環境を読むとそのチャンクまで読み込んでしまうので、あとに回す
			if (!level.hasChunksAt(pos.offset(-range, 0, -range), pos.offset(range, 0, range))) continue;
			it.remove();
			ready.add(flower);
		}
		for (BreedFlowerBlockEntity flower : ready) {
			if (flower.isRemoved() || flower.getLevel() != level) continue;
			catchUp(level, flower, Long.MAX_VALUE, false);
		}
	}

	/**
	 * 最後に育ちを見た時から（多くても {@code limit} ティック）の分だけ育てる。{@code grown_at} は今の花の時刻にする。
	 * 育ちだけを進め（芽 → つぼみ → 咲き、受粉していれば → 種）、自然な掛け合わせ・老い・枯れは進めない。
	 * {@code sleep}：寝ている間の分（{@link GardenRules#SLEEP_GROWTH}）か、離れている間の分（{@link GardenRules#CATCH_UP}）か。
	 */
	public static void catchUp(ServerLevel level, BreedFlowerBlockEntity flower, long limit, boolean sleep) {
		long now = now(level);
		long grownAt = flower.grownAt();
		flower.setGrownAt(now);
		if (grownAt < 0 || grownAt >= now) return;
		if (!(sleep ? GardenRules.SLEEP_GROWTH : GardenRules.CATCH_UP)) return;
		int speed = level.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
		int rolls = CatchUp.rolls(Math.min(now - grownAt, limit), speed, GardenRules.CATCH_UP_MAX_ROLLS, Randoms.of(level.getRandom()));
		grow(level, flower.getBlockPos(), flower, rolls);
	}

	/** {@code rolls} 回、ふだんのランダムティックと同じ確率で1段ずつ育てる。咲き（受粉していれば種）で止める。 */
	public static void grow(ServerLevel level, BlockPos pos, BreedFlowerBlockEntity flower, int rolls) {
		if (rolls <= 0 || flower.genome() == null) return;
		RandomSource random = level.getRandom();
		Fitness fitness = null;
		for (int i = 0; i < rolls; i++) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof BreedFlowerBlock)) return;
			FlowerStage stage = state.getValue(BreedFlowerBlock.STAGE);
			boolean ripening = stage == FlowerStage.BLOOM && flower.pollen() != null;
			if (!stage.isGrowing() && !ripening) return;
			if (fitness == null) fitness = FlowerFitness.of(level, pos, flower);
			if (random.nextDouble() >= BreedFlowerBlock.growthChance(level, pos, fitness)) continue;
			if (stage.isGrowing()) FlowerActions.grow(level, pos);
			else FlowerActions.ripen(level, pos);
		}
	}
}
