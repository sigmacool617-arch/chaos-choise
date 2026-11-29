package com.narezany.shahed;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/**
 * Дрон «Шахед». Появляется сбоку от игрока и ровно 2,5 секунды летит
 * к точке, где умер моб, игнорируя блоки (noClip). Там взрывается:
 * урон живым существам в кубе (3x3x3 ... 15x15x15 по уровню), блоки
 * не трогает. На V уровне урон достаёт и сквозь стены.
 */
public class EntityShahed extends Entity {

    /** Полёт всегда длится 2,5 секунды (20 тиков в секунду). */
    private static final int FLIGHT_TICKS = 50;

    /** Сколько тиков показывать вспышку взрыва. */
    private static final int FUSE = 10;

    private static final int STATE_FLYING = 0;
    private static final int STATE_BOOM = 1;

    /** Насколько сбоку от игрока появляется дрон. */
    private static final double SIDE_OFFSET = 4.0D;
    private static final double UP_OFFSET = 2.0D;

    /** Уровень зачарования, 1..5. */
    private int level = 1;

    /** Откуда дрон вылетел. */
    private double spawnX;
    private double spawnY;
    private double spawnZ;

    /** Куда летит. */
    private double targetX;
    private double targetY;
    private double targetZ;

    /** Кто запустил дрон: его взрывом не задеваем. */
    private Entity owner;

    private int age;
    private int fuse;
    private boolean exploded;
    private boolean soundPlayed;
    private boolean burstDone;

    /** Конструктор для клиента: сущность создаётся из NBT/пакета. */
    public EntityShahed(World world) {
        super(world);
        setSize(0.8F, 0.8F);
        noClip = true;
    }

    /** Запуск дрона сбоку от игрока к точке смерти моба. */
    public EntityShahed(World world, EntityPlayer owner, double targetX, double targetY,
                        double targetZ, int level) {
        this(world);
        this.owner = owner;
        this.level = Math.max(1, Math.min(5, level));
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;

        // справа от игрока, чуть выше плеча
        double yaw = Math.toRadians(owner.rotationYaw);
        this.spawnX = owner.posX - Math.cos(yaw) * SIDE_OFFSET;
        this.spawnY = owner.posY + UP_OFFSET;
        this.spawnZ = owner.posZ - Math.sin(yaw) * SIDE_OFFSET;

        setPosition(spawnX, spawnY, spawnZ);
        rotationYaw = (float) (Math.atan2(targetX - spawnX, targetZ - spawnZ) * 180.0D / Math.PI);
    }

    @Override
    protected void entityInit() {
        // 0 — летит, 1 — взрыв (нужно клиенту для частиц)
        getDataWatcher().addObject(20, (byte) STATE_FLYING);
    }

    public int getState() {
        return getDataWatcher().getWatchableObjectByte(20);
    }

    /** Клиенту: дрон уже взорвался (модель не рисуем). */
    public boolean isExploding() {
        return getState() == STATE_BOOM;
    }

    private void setState(int state) {
        getDataWatcher().updateObject(20, (byte) state);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (worldObj.isRemote) {
            if (!soundPlayed) {
                soundPlayed = true;
                // звук двигателя привязан к сущности и летит вместе с дроном
                playSound("shahed:drone", 1.0F, 1.0F);
            }
            spawnParticles();
            return;
        }

        if (getState() == STATE_BOOM) {
            if (++fuse > FUSE) {
                setDead();
            }
            return;
        }

        age++;
        if (age >= FLIGHT_TICKS) {
            setPosition(targetX, targetY, targetZ);
            explode();
            return;
        }

        // ровный полёт по прямой за отведённые 2,5 секунды
        double t = (double) age / (double) FLIGHT_TICKS;
        setPosition(
                spawnX + (targetX - spawnX) * t,
                spawnY + (targetY - spawnY) * t,
                spawnZ + (targetZ - spawnZ) * t);
    }

    /** Урон в кубе вокруг цели. Блоки не разрушаются. */
    private void explode() {
        if (!exploded) {
            exploded = true;
            DamageSource source = owner != null
                    ? new EntityDamageSource("shahed", owner)
                    : DamageSource.generic;

            // I: 3x3x3 ... V: 15x15x15
            double half = 1.5D * level;
            AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
                    targetX - half, targetY - half, targetZ - half,
                    targetX + half, targetY + half, targetZ + half);

            List entities = worldObj.getEntitiesWithinAABBExcludingEntity(this, box);
            float damage = Shahed.DAMAGE[level];
            boolean throughWalls = level >= 5;

            for (int i = 0; i < entities.size(); i++) {
                Entity entity = (Entity) entities.get(i);
                if (entity == owner || !(entity instanceof EntityLivingBase)) {
                    continue;
                }
                // до V уровня стены закрывают урон
                if (!throughWalls && !hasLineOfSight(entity)) {
                    continue;
                }
                ((EntityLivingBase) entity).attackEntityFrom(source, damage);
            }

            worldObj.playSoundEffect(targetX, targetY, targetZ, "shahed:explosion",
                    2.0F + level * 0.5F, 1.0F);
        }
        setState(STATE_BOOM);
        fuse = 0;
    }

    /** Прямая видимость от центра взрыва до существа. */
    private boolean hasLineOfSight(Entity entity) {
        Vec3 from = Vec3.createVectorHelper(targetX, targetY, targetZ);
        Vec3 to = Vec3.createVectorHelper(entity.posX, entity.posY + entity.height * 0.5D, entity.posZ);
        return worldObj.rayTraceBlocks(from, to) == null;
    }

    /** Дымный след и взрыв — только на клиенте. */
    private void spawnParticles() {
        if (getState() == STATE_BOOM) {
            if (!burstDone) {
                burstDone = true;
                spawnBurst();
            }
            // догорающий дым и пламя
            for (int i = 0; i < 2; i++) {
                worldObj.spawnParticle("largesmoke",
                        posX + (rand.nextDouble() - 0.5D) * (1.4D + level * 0.3D),
                        posY + rand.nextDouble() * (1.2D + level * 0.2D),
                        posZ + (rand.nextDouble() - 0.5D) * (1.4D + level * 0.3D),
                        0.0D, 0.06D, 0.0D);
            }
            worldObj.spawnParticle("flame",
                    posX + (rand.nextDouble() - 0.5D) * 1.2D,
                    posY + rand.nextDouble() * 0.8D,
                    posZ + (rand.nextDouble() - 0.5D) * 1.2D,
                    0.0D, 0.02D, 0.0D);
        } else {
            worldObj.spawnParticle("smoke", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
            worldObj.spawnParticle("flame", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Объёмный взрыв: вспышка, огненный шар, дым и ударная волна. */
    private void spawnBurst() {
        double spread = 0.7D + level * 0.3D;

        for (int i = 0; i < 2 + level; i++) {
            worldObj.spawnParticle("hugeexplosion", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
        }
        // огненный шар
        for (int i = 0; i < 10 + level * 4; i++) {
            double dx = (rand.nextDouble() - 0.5D) * spread;
            double dy = (rand.nextDouble() - 0.2D) * spread;
            double dz = (rand.nextDouble() - 0.5D) * spread;
            worldObj.spawnParticle("largeexplode",
                    posX + dx, posY + dy, posZ + dz,
                    dx * 4.0D, dy * 4.0D, dz * 4.0D);
        }
        // пламя
        for (int i = 0; i < 8 + level * 3; i++) {
            double dx = (rand.nextDouble() - 0.5D) * 2.4D * spread;
            double dy = rand.nextDouble() * 1.6D * spread;
            double dz = (rand.nextDouble() - 0.5D) * 2.4D * spread;
            worldObj.spawnParticle("flame",
                    posX + dx * 0.35D, posY + dy * 0.35D, posZ + dz * 0.35D,
                    dx, dy, dz);
        }
        // дым
        for (int i = 0; i < 14 + level * 5; i++) {
            double dx = (rand.nextDouble() - 0.5D) * 3.0D * spread;
            double dy = rand.nextDouble() * 2.0D * spread;
            double dz = (rand.nextDouble() - 0.5D) * 3.0D * spread;
            worldObj.spawnParticle("smoke",
                    posX + dx * 0.4D, posY + dy * 0.4D, posZ + dz * 0.4D,
                    dx * 0.35D, dy * 0.35D, dz * 0.35D);
        }
        // пыль по земле — ударная волна
        double ringRadius = 0.5D + level * 0.25D;
        int ring = 12 + level * 4;
        for (int i = 0; i < ring; i++) {
            double a = i * 2.0D * Math.PI / ring;
            worldObj.spawnParticle("cloud",
                    posX + Math.cos(a) * ringRadius, posY - 0.6D, posZ + Math.sin(a) * ringRadius,
                    Math.cos(a) * 0.5D, 0.02D, Math.sin(a) * 0.5D);
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        spawnX = tag.getDouble("SpawnX");
        spawnY = tag.getDouble("SpawnY");
        spawnZ = tag.getDouble("SpawnZ");
        targetX = tag.getDouble("TargetX");
        targetY = tag.getDouble("TargetY");
        targetZ = tag.getDouble("TargetZ");
        level = Math.max(1, Math.min(5, tag.getByte("Level")));
        age = tag.getInteger("Age");
        setState(tag.getByte("State"));
        setPosition(posX, posY, posZ);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        tag.setDouble("SpawnX", spawnX);
        tag.setDouble("SpawnY", spawnY);
        tag.setDouble("SpawnZ", spawnZ);
        tag.setDouble("TargetX", targetX);
        tag.setDouble("TargetY", targetY);
        tag.setDouble("TargetZ", targetZ);
        tag.setByte("Level", (byte) level);
        tag.setInteger("Age", age);
        tag.setByte("State", (byte) getState());
    }

    /** Дрон неуязвим: его нельзя сбить. */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }
}
