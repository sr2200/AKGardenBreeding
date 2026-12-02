package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.FitnessClass;
import com.akf.garden.core.fitness.FitnessEffect;
import com.akf.garden.data.GardenColors;
import com.akf.garden.registry.ModBlockEntities;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/**
 * 品種の花のブロックエンティティ（設計書 10章）：遺伝子（{@code genome}）と持ち主（{@code owner}）、受粉した時の父（{@code pollen}）、
 * 種を付けた回数（{@code seed_rounds}）、咲いてから受けたランダムティックの数（{@code bloom_age}、寿命）、寿命のずれ（{@code lifespan_shift}）、枯れた時刻（{@code withered_at}）、最後に出した適合度（{@code fitness}）、
 * 最後に育ちを見た花の時刻（{@code grown_at}、設計書 5.1.6）、お気に入りの名前（{@code favorite}、設計書 5.1.7）を持つ。
 * 遺伝子と適合度は着色に使うので、クライアントにも送る。描画用のデータ（{@link #getRenderData()}）は花びらの色と葉のつや（{@link FlowerLook}）。
 */
public class BreedFlowerBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private GenomeData genome;
	private UUID owner;
	/** 受粉した時の父の情報（設計書 10章）。受粉していなければ {@code null}。 */
	private PollenData pollen;
	/** 種を付けた回数（株の老い、設計書 5.1.1）。 */
	private int seedRounds;
	/** 咲いてから受けたランダムティックの数（寿命、設計書 5.1.1）。まだ咲いていなければ {@code -1}。 */
	private int bloomAge = -1;
	/** 寿命のずれ（1000 分の1日、±1.5日。設計書 5.1.1）。まだ決めていなければ {@link #NO_SHIFT}。 */
	private int lifespanShift = NO_SHIFT;
	/** 寿命のずれをまだ決めていない印。 */
	public static final int NO_SHIFT = Integer.MIN_VALUE;
	/** 枯れた時刻（ゲームの時刻、設計書 5.1.1）。枯れていない・まだ分からない時は {@code -1}。 */
	private long witheredAt = -1;
	/** 最後に出した適合度（0〜100）。まだ出していなければ {@code -1}。 */
	private int fitness = -1;
	/** 最後に育ちを見た花の時刻（設計書 5.1.6）。まだ分からない時は {@code -1}。 */
	private long grownAt = -1;
	/** お気に入りの株の名前（名札、設計書 5.1.7）。お気に入りでなければ {@code null}。 */
	private Component favorite;
	/** 覚えている適合度（理由つき）と、出した時刻。保存しない（読み込んだあとは読み直す）。 */
	private Fitness cachedFitness;
	private long cachedAt;
	/** 花びらの色（0xRRGGBB）。遺伝子が無い時は {@code -1}。 */
	private int petalColor = -1;

	public BreedFlowerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BREED_FLOWER, pos, state);
	}

	public GenomeData genome() {
		return genome;
	}

	public UUID owner() {
		return owner;
	}

	/** 遺伝子と持ち主を入れて、クライアントに知らせる。 */
	public void setData(GenomeData genome, UUID owner) {
		this.genome = genome;
		this.owner = owner;
		cachedFitness = null;
		updateColor();
		setChanged();
		sync();
	}

	/** 遺伝子だけを入れ替える（咲いた所の記録を足す時など）。 */
	public void setGenome(GenomeData genome) {
		setData(genome, owner);
	}

	public PollenData pollen() {
		return pollen;
	}

	/** 受粉した時の父を入れる（{@code null} で消す）。父の情報は表示に使わないので、クライアントには知らせない。 */
	public void setPollen(PollenData pollen) {
		this.pollen = pollen;
		setChanged();
	}

	public int seedRounds() {
		return seedRounds;
	}

	public void setSeedRounds(int seedRounds) {
		this.seedRounds = Math.max(0, seedRounds);
		setChanged();
	}

	/** 咲いてから受けたランダムティックの数。まだ咲いていなければ {@code -1}。 */
	public int bloomAge() {
		return bloomAge;
	}

	/** 咲いてから受けたランダムティックの数を入れる（表示に使わないので、クライアントには知らせない）。 */
	public void setBloomAge(int bloomAge) {
		if (this.bloomAge == bloomAge) return;
		this.bloomAge = bloomAge;
		setChanged();
	}

	/** 寿命のずれ（1000 分の1日）。まだ決めていなければ {@link #NO_SHIFT}。 */
	public int lifespanShift() {
		return lifespanShift;
	}

	/** 寿命のずれを入れる（表示に使わないので、クライアントには知らせない）。 */
	public void setLifespanShift(int lifespanShift) {
		if (this.lifespanShift == lifespanShift) return;
		this.lifespanShift = lifespanShift;
		setChanged();
	}

	public long witheredAt() {
		return witheredAt;
	}

	public void setWitheredAt(long witheredAt) {
		this.witheredAt = witheredAt;
		setChanged();
	}

	public long grownAt() {
		return grownAt;
	}

	/** 最後に育ちを見た花の時刻を入れる（ランダムティック・追いついた時）。表示に使わないので、クライアントには知らせない。 */
	public void setGrownAt(long grownAt) {
		if (this.grownAt == grownAt) return;
		this.grownAt = grownAt;
		setChanged();
	}

	/** お気に入りの名前。お気に入りでなければ {@code null}。 */
	public Component favorite() {
		return favorite;
	}

	public boolean isFavorite() {
		return favorite != null;
	}

	/** お気に入りにする（{@code null} でやめる）。 */
	public void setFavorite(Component favorite) {
		this.favorite = favorite;
		setChanged();
	}

	/** 最後に出した適合度。まだなら {@code -1}。 */
	public int fitness() {
		return fitness;
	}

	/** 覚えている適合度。{@code now} の時刻で古くなっていれば {@code null}。 */
	public Fitness cachedFitness(long now, int maxAge) {
		return cachedFitness != null && now - cachedAt < maxAge && now >= cachedAt ? cachedFitness : null;
	}

	/** 適合度を覚える。段（よく合う・合わないなど）が変わって色が変わる時だけ、クライアントに知らせる。 */
	public void rememberFitness(Fitness value, long now) {
		cachedFitness = value;
		cachedAt = now;
		boolean classChanged = fitness < 0 || FitnessClass.of(fitness) != value.fitnessClass();
		if (fitness != value.value()) {
			fitness = value.value();
			setChanged();
		}
		if (classChanged) {
			updateColor();
			sync();
		}
	}

	private void sync() {
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	private void updateColor() {
		if (genome == null) {
			petalColor = -1;
			return;
		}
		Phenotype look = Phenotype.of(genome.genome());
		int rgb = SpecialTint.apply(GardenColors.get().rgb(look), look.special(), SpecialTint.shiftOf(worldPosition.asLong()));
		petalColor = fitness < 0 ? rgb : FitnessEffect.tint(rgb, fitness);
	}

	@Override
	public Object getRenderData() {
		// よく合う花（適合度 80 以上）は葉につやが出る（設計書 4.5.3）
		return new FlowerLook(petalColor, genome != null && fitness >= 0 && FitnessClass.of(fitness) == FitnessClass.GOOD);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		genome = input.read("genome", GenomeData.CODEC).orElse(null);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		pollen = input.read("pollen", PollenData.CODEC).orElse(null);
		seedRounds = input.getIntOr("seed_rounds", 0);
		bloomAge = input.getIntOr("bloom_age", -1);
		lifespanShift = input.getIntOr("lifespan_shift", NO_SHIFT);
		witheredAt = input.getLongOr("withered_at", -1L);
		fitness = input.getIntOr("fitness", -1);
		grownAt = input.getLongOr("grown_at", -1L);
		favorite = input.read("favorite", ComponentSerialization.CODEC).orElse(null);
		cachedFitness = null;
		int before = petalColor;
		updateColor();
		// クライアントで遺伝子が届いた時：色が変わったら描き直す
		if (level != null && level.isClientSide() && before != petalColor) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (genome != null) output.store("genome", GenomeData.CODEC, genome);
		if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
		if (pollen != null) output.store("pollen", PollenData.CODEC, pollen);
		if (seedRounds > 0) output.putInt("seed_rounds", seedRounds);
		if (bloomAge >= 0) output.putInt("bloom_age", bloomAge);
		if (lifespanShift != NO_SHIFT) output.putInt("lifespan_shift", lifespanShift);
		if (witheredAt >= 0) output.putLong("withered_at", witheredAt);
		if (fitness >= 0) output.putInt("fitness", fitness);
		if (grownAt >= 0) output.putLong("grown_at", grownAt);
		if (favorite != null) output.store("favorite", ComponentSerialization.CODEC, favorite);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
