package com.example.astralbracer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public enum Power {
    LEAP(60, ChatFormatting.AQUA),
    STILLNESS(300, ChatFormatting.GREEN),
    SHOCKWAVE(120, ChatFormatting.LIGHT_PURPLE),
    DISCORD(300, ChatFormatting.YELLOW),
    SIPHON(80, ChatFormatting.RED),
    TRANSMUTE(40, ChatFormatting.GOLD);

    public final int cooldown;
    private final ChatFormatting color;

    Power(int cooldown, ChatFormatting color) {
        this.cooldown = cooldown;
        this.color = color;
    }

    public Component title() {
        return Component.translatable("power.astralbracer." + name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(color);
    }
}
