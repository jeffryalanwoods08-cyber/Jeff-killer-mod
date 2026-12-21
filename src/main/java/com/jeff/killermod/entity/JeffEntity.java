package com.jeff.killermod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

public class JeffEntity extends PathfinderMob {
    private static final EntityDataAccessor<Float> AGITATION = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> ATTACK_MODE = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BED_APPARITION = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.BOOLEAN);

    private int daysWithoutKill = 0;
    private long lastCheckedDay = -1;
    private int villagerKillCooldown = 0;
    private int knockCooldown = 0;
    private int whisperCooldown = 0;
    private int bedTimer = 0;

    public JeffEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.34D)
                .add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(AGITATION, 0.0F);
        this.entityData.define(ATTACK_MODE, false);
        this.entityData.define(BED_APPARITION, false);
    }

    public float getAgitationLevel() {
        return this.entityData.get(AGITATION);
    }

    public void setAgitationLevel(float value) {
        this.entityData.set(AGITATION, Math.min(5.0F, Math.max(0.0F, value)));
    }

    public boolean isAttackingMode() {
        return this.entityData.get(ATTACK_MODE);
    }

    public void setAttackingMode(boolean attacking) {
        this.entityData.set(ATTACK_MODE, attacking);
        if (attacking) {
            if (!this.getMainHandItem().is(Items.IRON_SWORD)) {
                this.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            }
        } else {
            if (!this.getMainHandItem().isEmpty()) {
                this.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        }
    }

    public void setBedApparition(boolean isBed) {
        this.entityData.set(BED_APPARITION, isBed);
        if (isBed) {
            this.bedTimer = 80;
            this.setNoAi(true);
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.25D, true));
        this.goalSelector.addGoal(2, new JeffPsychologicalGoal(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 40.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker.isAlive()) {
            this.setTarget(attacker);
            this.setAttackingMode(true);
        }
        this.setHealth(this.getMaxHealth());
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        this.setHealth(this.getMaxHealth());

        if (this.entityData.get(BED_APPARITION)) {
            bedTimer--;
            Player nearest = this.level().getNearestPlayer(this, 10.0D);
            if ((nearest != null && !nearest.isSleeping()) || bedTimer <= 0) {
                this.level().playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.7F, 0.5F);
                this.discard();
            }
            return;
        }

        long currentDay = this.level().getDayTime() / 24000L;
        if (lastCheckedDay == -1) {
            lastCheckedDay = currentDay;
        } else if (currentDay > lastCheckedDay) {
            lastCheckedDay = currentDay;
            daysWithoutKill++;
            setAgitationLevel(daysWithoutKill * 0.85F);
            if (daysWithoutKill >= 5) {
                setAttackingMode(true);
            }
        }

        if (villagerKillCooldown > 0) villagerKillCooldown--;
        if (knockCooldown > 0) knockCooldown--;
        if (whisperCooldown > 0) whisperCooldown--;

        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            setAttackingMode(true);
            if (getAgitationLevel() >= 3.5F && this.horizontalCollision) {
                breakObstaclesAround();
            }
        } else if (daysWithoutKill < 5) {
            setAttackingMode(false);
        }
    }

    private void breakObstaclesAround() {
        BlockPos pos = this.blockPosition();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 2; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos check = pos.offset(dx, dy, dz);
                    BlockState state = this.level().getBlockState(check);
                    if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof GlassBlock
                            || state.getBlock() instanceof StainedGlassBlock || state.getBlock() instanceof IronBarsBlock) {
                        this.level().destroyBlock(check, false);
                    }
                }
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        if (victim instanceof Player) {
            this.daysWithoutKill = 0;
            this.setAgitationLevel(0.0F);
            this.setAttackingMode(false);
            this.setTarget(null);
        } else if (victim instanceof Villager) {
            this.villagerKillCooldown = 240;
            this.setTarget(null);
            this.setAttackingMode(false);
        } else {
            this.setTarget(null);
            this.setAttackingMode(false);
        }
        return super.killedEntity(level, victim);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("DaysWithoutKill", this.daysWithoutKill);
        tag.putLong("LastCheckedDay", this.lastCheckedDay);
        tag.putFloat("Agitation", this.getAgitationLevel());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.daysWithoutKill = tag.getInt("DaysWithoutKill");
        this.lastCheckedDay = tag.getLong("LastCheckedDay");
        this.setAgitationLevel(tag.getFloat("Agitation"));
    }

    static class JeffPsychologicalGoal extends Goal {
        private final JeffEntity jeff;

        public JeffPsychologicalGoal(JeffEntity jeff) {
            this.jeff = jeff;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return jeff.getTarget() == null && !jeff.entityData.get(BED_APPARITION);
        }

        @Override
        public void tick() {
            Player player = jeff.level().getNearestPlayer(jeff, 50.0D);
            if (player == null || player.isCreative() || player.isSpectator()) return;

            jeff.getLookControl().setLookAt(player, 30.0F, 30.0F);

            if (jeff.villagerKillCooldown <= 0) {
                List<Villager> villagers = jeff.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(24.0D));
                if (!villagers.isEmpty()) {
                    jeff.setTarget(villagers.get(0));
                    return;
                }
            }

            if (jeff.daysWithoutKill >= 5 || jeff.getAgitationLevel() >= 4.0F) {
                jeff.setTarget(player);
                return;
            }

            boolean playerInside = !jeff.level().canSeeSky(player.blockPosition());
            double dist = jeff.distanceTo(player);

            if (playerInside) {
                if (dist > 4.0D) {
                    jeff.getNavigation().moveTo(player, 0.9D);
                } else {
                    jeff.getNavigation().stop();
                }

                if (jeff.knockCooldown <= 0 && dist <= 12.0D) {
                    jeff.level().playSound(null, jeff.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.85F);
                    jeff.knockCooldown = 70 + jeff.random.nextInt(80);
                }

                if (jeff.whisperCooldown <= 0 && dist <= 16.0D) {
                    jeff.level().playSound(null, player.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.HOSTILE, 0.9F, 0.6F);
                    jeff.whisperCooldown = 140 + jeff.random.nextInt(120);
                }
            } else {
                if (dist > 17.0D) {
                    jeff.getNavigation().moveTo(player, 0.95D);
                } else if (dist < 12.0D) {
                    jeff.getNavigation().stop();
                }

                if (isPlayerLookingAtJeff(player) && player.isSprinting() && dist < 28.0D) {
                    jeff.level().playSound(null, jeff.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6F, 1.6F);
                    jeff.setTarget(player);
                }
            }
        }

        private boolean isPlayerLookingAtJeff(Player player) {
            Vec3 viewVec = player.getViewVector(1.0F).normalize();
            Vec3 toJeff = new Vec3(jeff.getX() - player.getX(), jeff.getEyeY() - player.getEyeY(), jeff.getZ() - player.getZ()).normalize();
            return viewVec.dot(toJeff) > 0.82D;
        }
    }
}
