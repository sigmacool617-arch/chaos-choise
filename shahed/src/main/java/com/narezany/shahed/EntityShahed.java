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
    private static final int FUSE = 4;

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

    private int getState() {
        return getDataWatcher().getWatchableObjectByte(20);
    }

    private void setState(int state) {
        getDataWatcher().updateObject(20, (byte) state);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (worldObj.isRemote) {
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
            worldObj.playSoundEffect(targetX, targetY, targetZ, "random.explode", 1.0F, 1.0F);
        }
        setState(STATE_BOOM);
        fuse = 0;
    }

    /** Дымный след и вспышка — только на клиенте. */
    private void spawnParticles() {
        if (getState() == STATE_BOOM) {
            worldObj.spawnParticle("hugeexplosion", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
            worldObj.spawnParticle("flame", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
        } else {
            worldObj.spawnParticle("smoke", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
            worldObj.spawnParticle("flame", posX, posY, posZ, 0.0D, 0.0D, 0.0D);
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
