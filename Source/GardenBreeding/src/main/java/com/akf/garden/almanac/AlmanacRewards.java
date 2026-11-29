package com.akf.garden.almanac;

import com.akf.garden.AkGarden;
import com.akf.garden.block.FlowerActions;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.state.AlmanacState;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

import java.util.List;
import java.util.function.Consumer;

/**
 * 図鑑のごほうび（設計書 6.5）：図鑑に載せた数がそろった時に、持ち主に渡す。1つのごほうびは1回だけ（図鑑に {@code reward:<名前>} の印）。
 * つないでいない時は、次につないだ時に渡す。
 */
public final class AlmanacRewards {
	/** ごほうびの種の家系の、もとのバイオームの代わり（「図鑑のごほうび」）。 */
	public static final String REWARD_ORIGIN = AkGarden.MOD_ID + ":almanac";
	/** 1回に渡す種の数。 */
	public static final int SEEDS = 3;

	/**
	 * ごほうび1つ。
	 *
	 * @param id    名前（印に使う）
	 * @param named {@code true} なら名前付き品種の数、{@code false} なら見た目の品種の数で見る
	 * @param count 要る数
	 * @param give  渡す処理
	 */
	private record Reward(String id, boolean named, int count, Consumer<ServerPlayer> give) {
	}

	private static final List<Reward> REWARDS = List.of(
			new Reward("fertilizer_recipe", false, 5, p -> {
				p.awardRecipesByKey(List.of(ResourceKey.create(Registries.RECIPE, AkGarden.id("sport_fertilizer"))));
				give(p, new ItemStack(ModItems.SPORT_FERTILIZER, 2));
			}),
			new Reward("daisy", false, 12, p -> seeds(p, ModStrains.DAISY)),
			new Reward("bell", false, 24, p -> seeds(p, ModStrains.BELL)),
			new Reward("rose", false, 40, p -> seeds(p, ModStrains.ROSE)),
			// 野生では咲いていない（スニッファーの種から育てる）花の系統
			new Reward("torchflower", false, 56, p -> seeds(p, ModStrains.TORCHFLOWER)),
			new Reward("pitcher", false, 72, p -> seeds(p, ModStrains.PITCHER)),
			new Reward("fertilizer_named", true, 10, p -> give(p, new ItemStack(ModItems.SPORT_FERTILIZER, 4))));

	/** 図鑑の画面に出す、ごほうび1つの条件（設計書 6.4）。 */
	public record Goal(String id, boolean named, int count) {
		/** もらった印（図鑑の進捗の印）。 */
		public String flag() {
			return "reward:" + id;
		}
	}

	private AlmanacRewards() {
	}

	/** ごほうびの条件の一覧（渡す順）。 */
	public static List<Goal> goals() {
		return REWARDS.stream().map(r -> new Goal(r.id(), r.named(), r.count())).toList();
	}

	/** そろったごほうびを渡す。 */
	public static void check(ServerPlayer player) {
		AlmanacState state = AlmanacState.get(player.level().getServer());
		PlayerAlmanac almanac = state.of(player.getUUID());
		for (Reward r : REWARDS) {
			int have = r.named() ? almanac.named().size() : almanac.varieties().size();
			if (have < r.count() || !almanac.flag("reward:" + r.id())) continue;
			state.setDirty();
			r.give().accept(player);
			GardenAlmanac.diary(player.level().getServer(), player.getUUID(), GardenAlmanac.DIARY_REWARD, r.id());
			player.sendSystemMessage(Component.translatable("message.ak_garden.reward",
					Component.translatable("message.ak_garden.reward." + r.id())).withStyle(ChatFormatting.GREEN));
		}
	}

	/** その系統の見本の種を {@link #SEEDS} 粒（見本を順に使う）。家系の印を新しく1つ付ける。 */
	private static void seeds(ServerPlayer player, Strain strain) {
		for (int i = 0; i < SEEDS; i++) {
			String sample = strain.samples().get(i % strain.samples().size());
			long id;
			do {
				id = player.getRandom().nextLong();
			} while (id == 0L);
			GenomeData genome = GenomeData.of(GenomeNotation.parseGenome(sample)).withLineage(Lineage.wild(id, REWARD_ORIGIN));
			ItemStack stack = new ItemStack(strain.seeds());
			stack.set(ModDataComponents.GENOME, genome);
			give(player, stack);
		}
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		FlowerActions.give(player, stack, player.level(), player.blockPosition());
	}
}
