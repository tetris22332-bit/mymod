package com.example.astralbracer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

public class BracerItem extends Item {
    public BracerItem(Properties properties) {
        super(properties);
    }

    static Power power(ItemStack stack) {
        int i = stack.getTag() == null ? 0 : stack.getTag().getInt("CustomModelData");
        return Power.values()[Math.floorMod(i, Power.values().length)];
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) {
            return InteractionResultHolder.success(stack);
        }
        if (player.isShiftKeyDown()) {
            int next = (power(stack).ordinal() + 1) % Power.values().length;
            stack.getOrCreateTag().putInt("CustomModelData", next);
            player.displayClientMessage(Power.values()[next].title(), true);
            return InteractionResultHolder.consume(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        Power power = power(stack);
        Vec3 before = player.position();
        BlockHitResult aimed = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        LivingEntity target = power == Power.SIPHON ? findTarget(server, player) : null;
        boolean used = switch (power) {
            case LEAP -> leap(player);
            case STILLNESS -> stillness(server, player);
            case SHOCKWAVE -> shockwave(server, player);
            case DISCORD -> discord(server, player);
            case SIPHON -> siphon(server, player, target);
            case TRANSMUTE -> transmute(server, player);
        };
        if (!used) {
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, power.cooldown);
        server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 2.0F, 0.6F);
        Vec3 from = power == Power.SIPHON ? before.add(0, 1, 0) : before;
        Vec3 to = switch (power) {
            case LEAP -> player.position();
            case SIPHON -> target.position().add(0, 1, 0);
            case TRANSMUTE -> Vec3.atCenterOf(aimed.getBlockPos());
            default -> before;
        };
        Effects.start(server, power, from, to);
        return InteractionResultHolder.consume(stack);
    }

    private static List<LivingEntity> around(ServerLevel level, Player player, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive());
    }

    private boolean leap(Player player) {
        HitResult hit = player.pick(48, 0, false);
        if (hit.getType() != HitResult.Type.BLOCK || !(player instanceof ServerPlayer sp)) return false;
        BlockPos pos = ((BlockHitResult) hit).getBlockPos().relative(((BlockHitResult) hit).getDirection());
        sp.stopRiding();
        sp.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        sp.resetFallDistance();
        return true;
    }

    private boolean stillness(ServerLevel level, Player player) {
        for (LivingEntity e : around(level, player, 10)) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 9));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 4));
            e.setDeltaMovement(Vec3.ZERO);
            e.hurtMarked = true;
        }
        return true;
    }

    private boolean shockwave(ServerLevel level, Player player) {
        for (LivingEntity e : around(level, player, 7)) {
            e.hurt(level.damageSources().indirectMagic(player, player), 10.0F);
            e.knockback(2.5, player.getX() - e.getX(), player.getZ() - e.getZ());
            e.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY(), player.getZ(),
                20, 3, 0.5, 3, 0);
        return true;
    }

    private boolean discord(ServerLevel level, Player player) {
        List<Monster> mobs = level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(16));
        if (mobs.size() < 2) return false;
        for (int i = 0; i < mobs.size(); i++) {
            Mob mob = mobs.get(i);
            mob.setTarget(mobs.get((i + 1) % mobs.size()));
        }
        return true;
    }

    private static LivingEntity findTarget(ServerLevel level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(20));
        // blocks stop the beam
        end = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, player, start, end,
                new AABB(start, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive());
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private boolean siphon(ServerLevel level, Player player, LivingEntity target) {
        if (target == null || !target.hurt(level.damageSources().indirectMagic(player, player), 8.0F)) return false;
        player.heal(6.0F);
        return true;
    }

    private boolean transmute(ServerLevel level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        boolean changed = false;
        for (BlockPos pos : BlockPos.betweenClosed(hit.getBlockPos().offset(-1, -1, -1),
                hit.getBlockPos().offset(1, 1, 1))) {
            if (!level.mayInteract(player, pos)) continue;
            var state = level.getBlockState(pos);
            Block result = null;
            if (state.is(Blocks.WATER)) result = Blocks.ICE;
            else if (state.is(Blocks.LAVA)) result = Blocks.OBSIDIAN;
            else if (state.is(Blocks.SAND)) result = Blocks.GLASS;
            else if (state.is(Blocks.COBBLESTONE)) result = Blocks.STONE;
            else if (state.is(Blocks.DIRT)) result = Blocks.GRASS_BLOCK;
            if (result != null) {
                level.setBlockAndUpdate(pos, result.defaultBlockState());
                changed = true;
            }
        }
        return changed;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(ClientAnimations.EXTENSIONS);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(power(stack).title());
        tooltip.add(Component.translatable("tooltip.astralbracer.help"));
    }
}
