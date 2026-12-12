package com.akf.garden.show;

import com.akf.garden.almanac.GardenAlmanac;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.state.ShowState;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 村の品評会（設計書 7.4.2）：村の鐘の近くの看板は「村の看板」になり、品評会の日の昼に村人が見に来る。結果を出す時に花火を上げる。
 */
public final class VillageShow {
	/** 村の鐘を探す範囲（看板から）。 */
	public static final int BELL_RANGE = 48;
	/** 村人を呼ぶ範囲（看板から）。 */
	public static final int WATCH_RANGE = 32;
	/** 村人を集める所の広さ（看板から）。 */
	public static final int GATHER_RADIUS = 3;
	/** 見物の時間（その日の時刻）。 */
	public static final long DAY_FROM = 1000, DAY_TO = 11000;
	/** 村人の行き先を置き直す間隔（ティック）。 */
	public static final int INTERVAL = 200;

	private VillageShow() {
	}

	/** 村の看板か：村の品評会を切っていなくて、看板から {@link #BELL_RANGE} 以内に村の鐘（PoI {@code minecraft:meeting}）がある。 */
	public static boolean isVillageSign(ServerLevel level, BlockPos sign) {
		if (!GardenRules.SHOW_VILLAGE) return false;
		return level.getPoiManager().findClosest(h -> h.is(PoiTypes.MEETING), sign, BELL_RANGE, PoiManager.Occupancy.ANY).isPresent();
	}

	/** 品評会の日の昼なら、読み込まれている村の看板に村人を集める（{@link GardenShow} の時計から、{@link #INTERVAL} ごとに呼ぶ）。 */
	public static void tick(MinecraftServer server) {
		if (!GardenRules.SHOW_ENABLED || !GardenRules.SHOW_VILLAGE) return;
		ShowState state = ShowState.get(server);
		if (state.show() < 0 || GardenShow.daysLeft(state.show(), GardenAlmanac.day(server)) != 0) return;
		long time = server.overworld().getOverworldClockTime() % 24000L;
		if (time < DAY_FROM || time > DAY_TO) return;
		for (GlobalPos sign : state.signs().values()) {
			ServerLevel level = server.getLevel(sign.dimension());
			if (level == null || !level.isLoaded(sign.pos()) || !isVillageSign(level, sign.pos())) continue;
			gather(level, sign.pos());
		}
	}

	/** 看板の周りの大人の村人（眠っていない・取引していない）に、看板の近くへ行って看板を見るように言う。集めた数を返す。 */
	public static int gather(ServerLevel level, BlockPos sign) {
		List<Villager> villagers = level.getEntitiesOfClass(Villager.class, new AABB(sign).inflate(WATCH_RANGE),
				v -> v.isAlive() && !v.isBaby() && !v.isSleeping() && !v.isTrading());
		for (Villager v : villagers) {
			BlockPos spot = sign.offset(level.getRandom().nextIntBetweenInclusive(-GATHER_RADIUS, GATHER_RADIUS), 0,
					level.getRandom().nextIntBetweenInclusive(-GATHER_RADIUS, GATHER_RADIUS));
			v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(spot, 0.5f, 1));
			v.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(sign));
		}
		if (!villagers.isEmpty()) {
			level.sendParticles(ParticleTypes.NOTE, sign.getX() + 0.5, sign.getY() + 1.6, sign.getZ() + 0.5, 3, 0.4, 0.2, 0.4, 1.0);
		}
		return villagers.size();
	}

	/** 結果を出した時：村の品評会で金か銀を取った人の看板が読み込まれていれば、花火を1つ上げる。 */
	public static void celebrate(MinecraftServer server, Map<UUID, List<ShowState.Result>> results) {
		ShowState state = ShowState.get(server);
		results.forEach((player, list) -> {
			boolean won = list.stream().anyMatch(r -> r.village() && (r.ribbon().equals("gold") || r.ribbon().equals("silver")));
			GlobalPos sign = state.signs().get(player);
			if (!won || sign == null) return;
			ServerLevel level = server.getLevel(sign.dimension());
			if (level == null || !level.isLoaded(sign.pos())) return;
			launch(level, sign.pos());
		});
	}

	/** 看板の上に花火を1つ上げる。 */
	public static void launch(ServerLevel level, BlockPos sign) {
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(FireworkExplosion.Shape.STAR,
				IntList.of(0xF5D02E, 0xE03C3C, 0x9B4FCF), IntList.of(0xFFFFFF), true, true))));
		level.addFreshEntity(new FireworkRocketEntity(level, sign.getX() + 0.5, sign.getY() + 1.5, sign.getZ() + 0.5, rocket));
	}
}
