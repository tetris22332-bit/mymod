package com.example.astralbracer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** First-person hand animation, timed by the item cooldown. Client only. */
public class ClientAnimations {
    private static final float LENGTH = 16;

    public static final IClientItemExtensions EXTENSIONS = new IClientItemExtensions() {
            @Override
            public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partialTick, float equip, float swing) {
                Power power = BracerItem.power(stack);
                float left = player.getCooldowns().getCooldownPercent(stack.getItem(), partialTick);
                float age = (1 - left) * power.cooldown;
                if (left <= 0 || age >= LENGTH) return false;

                float t = age / LENGTH;
                float s = (float) Math.sin(t * Math.PI); // 0 -> 1 -> 0
                int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                pose.translate(side * 0.56F, -0.52F - equip * 0.6F, -0.72F);
                switch (power) {
                    case LEAP -> { // pull back, then thrust
                        pose.translate(0, 0, (float) Math.sin(t * Math.PI * 2) * 0.4F);
                    }
                    case STILLNESS -> { // raise and turn the wrist
                        pose.translate(-side * 0.3F * s, 0.35F * s, 0);
                        pose.mulPose(Axis.ZP.rotationDegrees(side * 360 * t));
                    }
                    case SHOCKWAVE -> { // lift, then slam down
                        float y = t < 0.6F ? t / 0.6F * 0.6F : 0.6F - (t - 0.6F) / 0.4F * 1.1F;
                        if (t > 0.9F) y = -0.5F * (1 - t) * 10;
                        pose.translate(-side * 0.25F * s, y, 0);
                        pose.mulPose(Axis.XP.rotationDegrees(-60 * s));
                    }
                    case DISCORD -> { // shake
                        pose.translate((float) Math.sin(age * 2.5F) * 0.08F * s, 0.2F * s, 0);
                        pose.mulPose(Axis.YP.rotationDegrees(side * 40 * s));
                    }
                    case SIPHON -> { // reach out and drag back
                        pose.translate(-side * 0.4F * s, 0.2F * s, -0.5F * s);
                        pose.mulPose(Axis.XP.rotationDegrees(-30 * s));
                    }
                    case TRANSMUTE -> { // circle
                        float a = t * (float) Math.PI * 4;
                        pose.translate((float) Math.cos(a) * 0.15F * s, (float) Math.sin(a) * 0.15F * s, 0);
                    }
                }
                return true;
            }
    };
}
