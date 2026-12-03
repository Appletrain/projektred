package org.agmas.projektred.mixin;

import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.logic.ProjektRedShop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// 客户端商店按角色 id 反查角色对象，覆写拿不到实例，所以直接拦静态入口
@Mixin(ShopContent.class)
public class ShopContentMixin {

    @Inject(method = "getShopEntries", at = @At("HEAD"), cancellable = true)
    private static void projektred$shop(ResourceLocation id, CallbackInfoReturnable<List<ShopEntry>> cir) {
        if (id != null && ProjektRedRole.PROJEKT_RED_ID.equals(id)) {
            cir.setReturnValue(ProjektRedShop.build());
        }
    }
}
