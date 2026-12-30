package com.example.astralbracer;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Multi-tick particle animations, one per power. */
@Mod.EventBusSubscriber(modid = AstralBracer.MODID)
public class Effects {
    private static final int LENGTH = 20;
    private static final List<Effect> ACTIVE = new ArrayList<>();

    private static class Effect {
        final ServerLevel level;
        final Power power;
        final Vec3 from, to;
        int age;

        Effect(ServerLevel level, Power power, Vec3 from, Vec3 to) {
            this.level = level;
            this.power = power;
            this.from = from;
            this.to = to;
        }
    }

    public static void start(ServerLevel level, Power power, Vec3 from, Vec3 to) {
        ACTIVE.add(new Effect(level, power, from, to));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ACTIVE.removeIf(e -> {
            draw(e);
            return ++e.age >= LENGTH;
        });
    }

    private static void draw(Effect e) {
        double t = e.age / (double) LENGTH;
        switch (e.power) {
            case LEAP -> {
                // collapsing ring at the start, rising spiral at the destination
                ring(e.level, ParticleTypes.PORTAL, e.from, 2 * (1 - t), t);
                spiral(e.level, ParticleTypes.END_ROD, e.to, 0.8, t);
            }
            case STILLNESS -> {
                // a dome that rises and stays
                double a = Math.min(1, t * 2) * Math.PI / 2;
                ring(e.level, ParticleTypes.HAPPY_VILLAGER, e.from, 10 * Math.cos(a), 6 * Math.sin(a));
            }
            case SHOCKWAVE -> {
                ring(e.level, ParticleTypes.DRAGON_BREATH, e.from, 7 * t, 0.2);
                ring(e.level, ParticleTypes.CRIT, e.from, 6 * t, 1.0);
            }
            case DISCORD -> {
                spiral(e.level, ParticleTypes.WAX_ON, e.from, 1.5, t);
                ring(e.level, ParticleTypes.ENCHANT, e.from, 16 * t, 1.5);
            }
            case SIPHON -> {
                // orbs flow from the target back to the player
                for (int i = 0; i < 6; i++) {
                    double k = (t * 2 + i / 6.0) % 1;
                    point(e.level, ParticleTypes.DAMAGE_INDICATOR, e.to.lerp(e.from, k));
                    point(e.level, ParticleTypes.FLAME, e.from.lerp(e.to, k));
                }
            }
            case TRANSMUTE -> {
                spiral(e.level, ParticleTypes.FLAME, e.to, 2.2 * (1 - t), t);
                ring(e.level, ParticleTypes.WAX_OFF, e.to, 2.2, t * 2);
            }
        }
    }

    private static void point(ServerLevel level, ParticleOptions p, Vec3 v) {
        level.sendParticles(p, v.x, v.y, v.z, 1, 0, 0, 0, 0);
    }

    private static void ring(ServerLevel level, ParticleOptions p, Vec3 c, double radius, double height) {
        int n = 8 + (int) (radius * 6);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            point(level, p, c.add(Math.cos(a) * radius, height, Math.sin(a) * radius));
        }
    }

    private static void spiral(ServerLevel level, ParticleOptions p, Vec3 c, double radius, double t) {
        for (int i = 0; i < 3; i++) {
            double a = t * 12 + i * Math.PI * 2 / 3;
            point(level, p, c.add(Math.cos(a) * radius, t * 2.5, Math.sin(a) * radius));
        }
    }
}
