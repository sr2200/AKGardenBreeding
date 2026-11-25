package com.akf.garden.client.mixin;

import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** アイテムモデルの選び方（{@code minecraft:select} の {@code property}）の表。Fabric API に足す仕組みが無いので、ここから {@code ak_garden:strain} を足す。 */
@Mixin(SelectItemModelProperties.class)
public interface SelectItemModelPropertiesAccessor {
	@Accessor("ID_MAPPER")
	static ExtraCodecs.LateBoundIdMapper<Identifier, SelectItemModelProperty.Type<?, ?>> akGarden$idMapper() {
		throw new AssertionError();
	}
}
