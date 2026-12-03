package org.agmas.projektred.mixin.client;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.content.block_entity.PlateTrayBlockEntity;
import io.wifi.starrailexpress.index.TMMParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让杀手阵营也能看见红下过毒的盘子。
 *
 * SRE 原版在 BeveragePlateBlockEntityMixin 里画毒粒子，但先判 armorer（防毒的人）非空，
 * 没有防御剂就直接 return；而红下毒只写 poisoner，那道门永远过不去，所以杀手阵营看不到。
 * 这里绕开那个前提，补一条只给杀手阵营的路径：盘子上有下毒者、又没有防御剂时补画。
 * 有防御剂的情况 SRE 自己会画，这里不重复，避免概率叠加。
 * 概率门沿用原版的 17/20，让观感与毒师下毒一致。
 *
 * 观察者用客户端缓存的阵营，即 SREClient.isKiller()，判的是看的人而不是下毒的人。
 */
@Mixin(PlateTrayBlockEntity.class)
public class PoisonPlateViewMixin {

    @Inject(method = "clientTick", at = @At("HEAD"))
    private static void projektred$seePoisonedPlate(Level world, BlockPos pos, BlockState state,
                                                    BlockEntity blockEntity, CallbackInfo ci) {
        if (!(blockEntity instanceof PlateTrayBlockEntity plate)) return;
        if (plate.getPoisoner() == null) return;
        if (plate.getArmorer() != null) return;
        if (!SREClient.isKiller()) return;
        if (world.random.nextInt(20) < 17) return;
        world.addParticle(TMMParticles.POISON,
                pos.getX() + 0.5d, pos.getY(), pos.getZ() + 0.5d,
                0.0d, 0.05000000074505806d, 0.0d);
    }
}
