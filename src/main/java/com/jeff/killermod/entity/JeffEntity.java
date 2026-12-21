package com.jeff.killermod.entity;

import com.jeff.killermod.JeffKillerMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

public class JeffEntity extends PathfinderMob {
    private static final EntityDataAccessor<Float> AGITATION = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> ATTACK_MODE = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BED_APPARITION = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> MIRAGE = SynchedEntityData.defineId(JeffEntity.class, EntityDataSerializers.BOOLEAN);

    private static final String[] HOUSE_WHISPERS = {
            "Я вижу тебя через окно...",
            "Зачем ты прячешься? Мы же только начали играть.",
            "Не ложись спать.",
            "Двери не спасут тебя, когда я перестану сдерживаться...",
            "У тебя такое милое укрытие. Жаль его ломать.",
            "Я прямо за стеной."
    };

    private static final String[] CHASE_WHISPERS = {
            "БЕГИ!",
            "ТЫ ЗАМЕТИЛ МЕНЯ!",
            "GO TO SLEEP!",
            "Я ПОЙМАЮ ТЕБЯ!"
    };

    private int daysWithoutKill = 0;
    private long lastCheckedDay = -1;
    private int villagerKillCooldown = 0;
    private int knockCooldown = 0;
    private int whisperCooldown = 0;
    private int lightExtinguishCooldown = 0;
    private int noteCooldown = 0;
    private int mirageSpawnCooldown = 0;
    private int bedTimer = 0;
    private int mirageTimer = 0;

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
        this.entityData.define(MIRAGE, false);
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

    public void setMirage(boolean isMirage) {
        this.entityData.set(MIRAGE, isMirage);
        if (isMirage) {
            this.mirageTimer = 140; // Двойник живет 7 секунд
        }
    }

    public boolean isMirage() {
        return this.entityData.get(MIRAGE);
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
        // Если это двойник-мираж — исчезает в дыму от любого удара
        if (this.isMirage()) {
            vanishMirage();
            return false;
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker.isAlive()) {
            this.setTarget(attacker);
            this.setAttackingMode(true);
        }
        this.setHealth(this.getMaxHealth());
        return false;
    }

    private void vanishMirage() {
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0D, this.getZ(), 20, 0.3D, 0.6D, 0.3D, 0.02D);
            serverLevel.playSound(null, this.blockPosition(), SoundEvents.PHANTOM_AMBIENT, SoundSource.HOSTILE, 0.8F, 0.5F);
        }
        this.discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        this.setHealth(this.getMaxHealth());

        // Поведение фальшивого двойника-миража
        if (this.isMirage()) {
            mirageTimer--;
            Player nearest = this.level().getNearestPlayer(this, 25.0D);
            if (nearest != null) {
                this.getLookControl().setLookAt(nearest, 30.0F, 30.0F);
                if (this.distanceTo(nearest) < 3.5D || mirageTimer <= 0) {
                    vanishMirage();
                }
            } else if (mirageTimer <= 0) {
                this.discard();
            }
            return;
        }

        // Поведение скримера над кроватью
        if (this.entityData.get(BED_APPARITION)) {
            bedTimer--;
            Player nearest = this.level().getNearestPlayer(this, 10.0D);
            if (nearest != null && !nearest.isSleeping()) {
                nearest.displayClientMessage(Component.literal("Доброе утро...").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            }
            if ((nearest != null && !nearest.isSleeping()) || bedTimer <= 0) {
                this.level().playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.7F, 0.5F);
                this.discard();
            }
            return;
        }

        // Подсчет дней без убийства и рост тряски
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
        if (lightExtinguishCooldown > 0) lightExtinguishCooldown--;
        if (noteCooldown > 0) noteCooldown--;
        if (mirageSpawnCooldown > 0) mirageSpawnCooldown--;

        // 1. Гашение факелов и фонарей вокруг Джеффа
        if (lightExtinguishCooldown <= 0) {
            extinguishNearbyLights();
            lightExtinguishCooldown = 45;
        }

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

    private void extinguishNearbyLights() {
        BlockPos pos = this.blockPosition();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    BlockPos check = pos.offset(dx, dy, dz);
                    BlockState state = this.level().getBlockState(check);
                    Block block = state.getBlock();
                    if (block instanceof TorchBlock || block instanceof LanternBlock || block instanceof CandleBlock) {
                        this.level().destroyBlock(check, true);
                        this.level().playSound(null, check, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.6F, 0.8F);
                        return; // Гасит по одному источнику света за раз для нагнетания жути
                    }
                }
            }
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

    private void dropThreatNoteNear(Player player) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag tag = book.getOrCreateTag();
        tag.putString("title", "Не спи");
        tag.putString("author", "Jeff");

        ListTag pages = new ListTag();
        String pageText = "{\"text\":\"Я стою под твоим окном.\\nДней без игры: " + daysWithoutKill +
                "\\nМои руки уже дрожат. Когда терпение лопнет — твои двери не выдержат.\\n\\nGo to sleep.\"}";
        pages.add(StringTag.valueOf(pageText));
        tag.put("pages", pages);

        ItemEntity itemEntity = new ItemEntity(this.level(), this.getX(), this.getY() + 0.5D, this.getZ(), book);
        this.level().addFreshEntity(itemEntity);
        this.level().playSound(null, this.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.HOSTILE, 1.0F, 0.7F);
        player.displayClientMessage(Component.literal("Кто-то оставил записку снаружи...").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC), true);
    }

    private void spawnMirageNear(Player player) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;
        for (int i = 0; i < 10; i++) {
            int dx = (this.random.nextBoolean() ? 1 : -1) * (6 + this.random.nextInt(8));
            int dz = (this.random.nextBoolean() ? 1 : -1) * (6 + this.random.nextInt(8));
            BlockPos candidate = serverLevel.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().offset(dx, 0, dz));
            if (serverLevel.getBlockState(candidate).isAir()) {
                JeffEntity mirage = JeffKillerMod.JEFF.get().create(serverLevel);
                if (mirage != null) {
                    mirage.moveTo(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D, 0, 0);
                    mirage.setMirage(true);
                    serverLevel.addFreshEntity(mirage);
                    return;
                }
            }
        }
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity victim) {
        if (victim instanceof Player p) {
            p.displayClientMessage(Component.literal("Go to sleep...").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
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
            return jeff.getTarget() == null && !jeff.entityData.get(BED_APPARITION) && !jeff.isMirage();
        }

        @Override
        public void tick() {
            Player player = jeff.level().getNearestPlayer(jeff, 50.0D);
            if (player == null || player.isCreative() || player.isSpectator()) return;

            jeff.getLookControl().setLookAt(player, 30.0F, 30.0F);

            // 3. Спавн двойников-миражей, когда тряска растет
            if (jeff.getAgitationLevel() >= 1.5F && jeff.mirageSpawnCooldown <= 0) {
                jeff.spawnMirageNear(player);
                jeff.mirageSpawnCooldown = 360 + jeff.random.nextInt(240);
            }

            // Охота на жителей в деревне
            if (jeff.villagerKillCooldown <= 0) {
                List<Villager> villagers = jeff.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(24.0D));
                if (!villagers.isEmpty()) {
                    player.displayClientMessage(Component.literal("Кто-то из жителей слишком громко дышит...").withStyle(ChatFormatting.RED), true);
                    jeff.setTarget(villagers.get(0));
                    return;
                }
            }

            // Финальный срыв с эффектом тьмы и выбиванием дверей
            if (jeff.daysWithoutKill >= 5 || jeff.getAgitationLevel() >= 4.0F) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
                player.displayClientMessage(Component.literal("ХВАТИТ ПРЯТАТЬСЯ! ПОРА СПАТЬ!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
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

                // 2. Фразы Джеффа над хотбаром + шепот
                if (jeff.whisperCooldown <= 0 && dist <= 16.0D) {
                    String phrase = HOUSE_WHISPERS[jeff.random.nextInt(HOUSE_WHISPERS.length)];
                    player.displayClientMessage(Component.literal(phrase).withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
                    jeff.level().playSound(null, player.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.HOSTILE, 0.9F, 0.6F);
                    jeff.whisperCooldown = 140 + jeff.random.nextInt(120);
                }

                // 4. Записка с угрозами у порога дома
                if (jeff.noteCooldown <= 0 && dist <= 8.0D) {
                    jeff.dropThreatNoteNear(player);
                    jeff.noteCooldown = 2400; // Раз в 2 минуты у дома
                }
            } else {
                if (dist > 17.0D) {
                    jeff.getNavigation().moveTo(player, 0.95D);
                } else if (dist < 12.0D) {
                    jeff.getNavigation().stop();
                }

                // 5. Эффект тьмы + фраза над хотбаром при побеге от Джеффа
                if (isPlayerLookingAtJeff(player) && player.isSprinting() && dist < 28.0D) {
                    String chaseMsg = CHASE_WHISPERS[jeff.random.nextInt(CHASE_WHISPERS.length)];
                    player.displayClientMessage(Component.literal(chaseMsg).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, false, false));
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
