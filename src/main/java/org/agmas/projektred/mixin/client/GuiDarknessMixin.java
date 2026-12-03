package org.agmas.projektred.mixin.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.agmas.projektred.client.ProjektRedFearClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 恐惧的全屏黑。
 *
 * 原版 DARKNESS 只有屏幕四周的暗边脉动，强度不够叫「整屏黑」，所以在 GUI 渲染尾端补一层。
 * 判据用客户端恐惧锁，不用 DARKNESS 效果:推力撞墙会提前结束恐惧，而效果还在，
 * 按效果画会多出几秒不该有的黑。透明度在 ProjektRedFearClient 里算：
 * 锁定 3 秒全程满黑，解锁后再走 2 秒线性渐亮，不一次跳回白屏。
 *
 * 注入目标 net.minecraft.client.gui.Gui#render(GuiGraphics, DeltaTracker)，即 method_1753。
 */
@Mixin(Gui.class)
public class GuiDarknessMixin {

    @Inject(method = "render", at = @At("TAIL"))
    private void projektred$fearOverlay(GuiGraphics guiGraphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        int alpha = ProjektRedFearClient.overlayAlpha();
        if (alpha == 0) return;
        Minecraft client = Minecraft.getInstance();
        if (client.getWindow() == null) return;
        guiGraphics.fill(0, 0, client.getWindow().getGuiScaledWidth(),
                client.getWindow().getGuiScaledHeight(), alpha);
    }
}
