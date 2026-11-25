package com.akf.garden.state;

import com.akf.garden.AkGarden;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** プレイヤーごとの図鑑（SavedData {@code ak_garden:almanac}、設計書 6章・10章）。 */
public final class AlmanacState extends SavedData {
	public static final Codec<AlmanacState> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, PlayerAlmanac.CODEC)
			.fieldOf("players").codec().xmap(AlmanacState::new, s -> s.players);

	public static final SavedDataType<AlmanacState> TYPE = new SavedDataType<>(AkGarden.id("almanac"), AlmanacState::new, CODEC, null);

	private final Map<UUID, PlayerAlmanac> players = new HashMap<>();

	private AlmanacState() {
	}

	private AlmanacState(Map<UUID, PlayerAlmanac> loaded) {
		players.putAll(loaded);
	}

	public static AlmanacState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** その人の図鑑（無ければ作る）。書いたら {@link #setDirty()} を呼ぶ。 */
	public PlayerAlmanac of(UUID player) {
		return players.computeIfAbsent(player, u -> new PlayerAlmanac());
	}
}
