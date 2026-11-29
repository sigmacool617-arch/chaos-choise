package com.narezany.shahed;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.world.World;

/**
 * Дрон «Шахед». Летит по прямой к точке, где умер моб, игнорируя блоки
 * (noClip), и там взрывается: урон живым существам в кубе 3x3x3 вокруг
 * цели, блоки не трогает.
 */
public class EntityShahed extends Entity {

    /** Скорость, блоков за тик. */
    private static final double SPEED = 0.55D;

    /** Сколько тиков показывать вспышку взрыва. */
    private static final int FUSE = 10;

    /** Страховка: если дрон почему-то не долетел. */
    private static final int MAX_AGE = 400;

    private static final int STATE_FLYING = 0;
    private static final int STATE_BOOM = 1;

    /** Уровень зачарования, 1..5. */
    private int level = 1;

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

    /** Запуск дрона с плеча игрока к точке смерти моба. */
    public EntityShahed(World world, EntityPlayer owner, double targetX, double targetY,
                        double targetZ, int level) {
        this(world);
        this.owner = owner;
        this.level = Math.max(1, Math.min(5, level));
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;
        setPosition(owner.posX, owner.posY + 2.5D, owner.posZ);
        rotationYaw = owner.rotationYaw;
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

        if (++age > MAX_AGE) {
            setDead();
            return;
        }

        double dx = targetX - posX;
        double dy = targetY - posY;
        double dz = targetZ - posZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (distance <= SPEED) {
            setPosition(targetX, targetY, targetZ);
            explode();
            return;
        }

        double step = SPEED / distance;
        setPosition(posX + dx * step, posY + dy * step, posZ + dz * step);
        rotationYaw = (float) (Math.atan2(dx, dz) * 180.0D / Math.PI);
    }

    /** Урон в кубе 3x3x3 вокруг цели. Блоки не разрушаются. */
    private void explode() {
        if (!exploded) {
            exploded = true;
            DamageSource source = owner != null
                    ? new EntityDamageSource("shahed", owner)
                    : DamageSource.generic;
            AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
                    targetX - 1.5D, targetY - 1.5D, targetZ - 1.5D,
                    targetX + 1.5D, targetY + 1.5D, targetZ + 1.5D);
            List entities = worldObj.getEntitiesWithinAABBExcludingEntity(this, box);
            float damage = Shahed.DAMAGE[Math.max(1, Math.min(5, level))];
            for (int i = 0; i < entities.size(); i++) {
                Entity entity = (Entity) entities.get(i);
                if (entity == owner || !(entity instanceof EntityLivingBase)) {
                    continue;
                }
                ((EntityLivingBase) entity).attackEntityFrom(source, damage);
            }
            worldObj.playSoundEffect(targetX, targetY, targetZ, "shahed:explosion", 4.0F, 1.0F);
        }
        setState(STATE_BOOM);
        fuse = 0;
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
                        posX + (rand.nextDouble() - 0.5D) * 1.4D,
                        posY + rand.nextDouble() * 1.2D,
                        posZ + (rand.nextDouble() - 0.5D) * 1.4D,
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

    /** Один объёмный взрыв: вспышка, огненный шар, дым и ударная волна. */
    private void spawnBurst() {
        for (int i = 0; i < 3; i++) {
            worldObj.spawnParticle("hugeexplosion", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
        }
        // огненный шар
        for (int i = 0; i < 18; i++) {
            double dx = (rand.nextDouble() - 0.5D) * 0.6D;
            double dy = (rand.nextDouble() - 0.2D) * 0.6D;
            double dz = (rand.nextDouble() - 0.5D) * 0.6D;
            worldObj.spawnParticle("largeexplode",
                    posX + dx, posY + dy, posZ + dz,
                    dx * 4.0D, dy * 4.0D, dz * 4.0D);
        }
        // пламя
        for (int i = 0; i < 14; i++) {
            double dx = (rand.nextDouble() - 0.5D) * 2.4D;
            double dy = rand.nextDouble() * 1.6D;
            double dz = (rand.nextDouble() - 0.5D) * 2.4D;
            worldObj.spawnParticle("flame",
                    posX + dx * 0.35D, posY + dy * 0.35D, posZ + dz * 0.35D,
                    dx, dy, dz);
        }
        // дым
        for (int i = 0; i < 24; i++) {
            double dx = (rand.nextDouble() - 0.5D) * 3.0D;
            double dy = rand.nextDouble() * 2.0D;
            double dz = (rand.nextDouble() - 0.5D) * 3.0D;
            worldObj.spawnParticle("smoke",
                    posX + dx * 0.4D, posY + dy * 0.4D, posZ + dz * 0.4D,
                    dx * 0.35D, dy * 0.35D, dz * 0.35D);
        }
        // пыль по земле — ударная волна
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10.0D;
            worldObj.spawnParticle("cloud",
                    posX + Math.cos(a) * 0.7D, posY - 0.6D, posZ + Math.sin(a) * 0.7D,
                    Math.cos(a) * 0.5D, 0.02D, Math.sin(a) * 0.5D);
        }
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        targetX = tag.getDouble("TargetX");
        targetY = tag.getDouble("TargetY");
        targetZ = tag.getDouble("TargetZ");
        level = tag.getByte("Level");
        age = tag.getInteger("Age");
        setState(tag.getByte("State"));
        setPosition(posX, posY, posZ);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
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
