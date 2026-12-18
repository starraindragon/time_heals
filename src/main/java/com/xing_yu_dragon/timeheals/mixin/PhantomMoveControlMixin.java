package com.xing_yu_dragon.timeheals.mixin;

import com.xing_yu_dragon.timeheals.TimeEffects;
import com.xing_yu_dragon.timeheals.TimeHealsConfig;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 时间混乱对幻翼的移速修正。
 *
 * <p>幻翼的 {@code PhantomMoveControl} 使用自己的 {@code speed} 字段直接写 deltaMovement，
 * 不读取 MOVEMENT_SPEED 属性，因此 TimeEffects 给属性加的减速修饰符对幻翼无效。
 * 这里在控制 tick 末尾按效果层数修正它写入的速度：
 * 第 I 层缩放目标速度分量（保留原有的 0.8 惯性插值）；
 * 第 II/III 层冻结飞行速度。第 II 层仍然保留 AI（可以攻击），
 * 第 III 层的“无法攻击”仍由 TimeEffects.stripAi() 设置的 noAi 负责。
 */
@Mixin(targets = "net.minecraft.world.entity.monster.Phantom$PhantomMoveControl")
public abstract class PhantomMoveControlMixin {

    @Shadow
    @Final
    private Phantom this$0;

    @Unique
    private Vec3 timeheals$previousDelta;

    @Inject(method = "tick", at = @At("HEAD"))
    private void timeheals$capturePreviousDelta(CallbackInfo ci) {
        this.timeheals$previousDelta = this.this$0.getDeltaMovement();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void timeheals$applyTimeConfusion(CallbackInfo ci) {
        Phantom phantom = this.this$0;
        MobEffectInstance effect = phantom.getEffect(TimeEffects.TIME_CONFUSION);
        Vec3 previous = this.timeheals$previousDelta;
        if (effect == null || previous == null) {
            return;
        }
        Vec3 current = phantom.getDeltaMovement();
        if (current.equals(previous)) {
            // 本次控制 tick 没有写入新速度（例如水平距离过小提前返回），不要破坏原有惯性
            return;
        }
        int layer = Math.max(0, effect.getAmplifier());
        if (layer >= 1) {
            // 第 II 层只冻结移动，不设置 noAi，AI 仍然运行；
            // 第 III 层的 noAi 由 TimeEffects 维护，负责阻止攻击。
            phantom.setDeltaMovement(Vec3.ZERO);
            return;
        }

        // PhantomMoveControl 写出的速度是 old + (target - old) * 0.2。
        // 仅把 target 分量乘以 (1 + LAYER1_SPEED)，保留旧的 0.8 惯性分量。
        double factor = 1.0D + TimeHealsConfig.LAYER1_SPEED;
        Vec3 desired = previous.scale(0.8D).add(current.subtract(previous.scale(0.8D)).scale(factor));
        phantom.setDeltaMovement(desired);
    }
}
