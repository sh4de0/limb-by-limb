package fr.limbbylimb.limb;

import fr.limbbylimb.ModContent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;
import java.util.UUID;

//? if >=26.1 {
/*import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
*///?} else {
import net.minecraft.nbt.CompoundTag;
//?}

/**
 * A limb (or a head) torn off a player or a mob ({@code server.Dismemberment} throws it off the body), lying
 * where it fell for the server's set time ({@code server.ServerConfig}), then sinking into the ground and
 * gone. Never saved. Synced to the clients: which limb, whose (by UUID: they draw it in that player's skin,
 * or as that mob was drawn), what that body is made of ({@link BodyKind}) and how big, and when it goes. It flies, bounces and slides with simple physics, run alike on the server and the clients (the
 * server's positions correct them); each client tumbles it on its own while it flies and lays it flat on
 * a side once it rests ({@link #orientation}), which only changes how it is drawn.
 */
public class SeveredLimb extends Entity {

    private static final EntityDataAccessor<Byte> DATA_LIMB = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_OWNER = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Long> DATA_EXPIRES = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Byte> DATA_BODY = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> DATA_SCALE = SynchedEntityData.defineId(SeveredLimb.class, EntityDataSerializers.FLOAT);

    /** The middle of a head (model pixels, from the neck): what it turns about and lies on. */
    public static final Vector3fc HEAD_CENTER = new Vector3f(0.0F, -4.0F, 0.0F);
    /** A head's size (blocks): its 8 pixels and its hat layer. */
    private static final EntityDimensions HEAD_SIZE = EntityDimensions.fixed(0.5F, 0.5F);
    /** Falling at least this fast, a landing is heard. */
    private static final double AUDIBLE_LANDING = 0.12;
    /**
     * Moved by its own physics on the server and on every client: {@code PLAYER} is the mover type vanilla
     * treats as simulated on both sides (since 26.1, {@code SELF} on a client trips an assertion when the
     * game runs from an IDE, as NeoForge's development runs do); for an entity that is not a player it
     * moves exactly as {@code SELF} does.
     */
    private static final MoverType OWN_PHYSICS = MoverType.PLAYER;
    private static final UUID NO_OWNER = new UUID(0L, 0L);

    /** How it is drawn: turned from hanging straight down, the hand or foot below, facing like the body it left. */
    private final Quaternionf orientation = new Quaternionf();
    private final Quaternionf previousOrientation = new Quaternionf();
    /** Turn per tick while it flies: axis times radians. */
    private final Vector3f spin = new Vector3f();
    private boolean oriented;
    /** Client: how far its elbow or knee gives (radians), and the speed it does; how it moves, a little late; how high it is over the ground (blocks). */
    private float bend;
    private float previousBend;
    private float bendSpeed;
    private Vec3 drift = Vec3.ZERO;
    private Vec3 previousDrift = Vec3.ZERO;
    private float clearance = LimbTuning.GROUND_PROBE;
    private float previousClearance = LimbTuning.GROUND_PROBE;
    /**
     * Client: how far from its place it is drawn, at the start and the end of this tick. The server's
     * corrections (its own run of the physics is a tick or so apart, and they arrive between any two
     * frames) are drawn as a gap that closes, not a jump.
     */
    private Vec3 correctionBefore = Vec3.ZERO;
    private Vec3 correction = Vec3.ZERO;
    /** Whether it has ticked on this client, and is ticking now (its own moves are not corrections). */
    private boolean ticked;
    private boolean ticking;

    public SeveredLimb(EntityType<? extends SeveredLimb> type, Level level) {
        super(type, level);
    }

    /** A limb thrown off {@code owner}'s body from {@code at} (its feet), not yet added to the level. */
    public static SeveredLimb create(Level level, LivingEntity owner, Limb limb, Vec3 at, Vec3 motion, float bodyYaw, int lifetimeTicks) {
        SeveredLimb severed = new SeveredLimb(ModContent.severedLimb(), level);
        severed.setPos(at);
        severed.setDeltaMovement(motion);
        severed.setYRot(bodyYaw);
        severed.entityData.set(DATA_LIMB, (byte) limb.ordinal());
        severed.entityData.set(DATA_OWNER, owner.getUUID().toString());
        BodyKind kind = LimbBodies.kind(owner);
        severed.entityData.set(DATA_BODY, (byte) (kind == null ? BodyKind.FLESH : kind).ordinal());
        severed.entityData.set(DATA_SCALE, LimbBodies.frameScale(owner));
        severed.entityData.set(DATA_EXPIRES, level.getGameTime() + lifetimeTicks);
        severed.refreshDimensions();
        return severed;
    }

    //? if >=1.20.5 {
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_LIMB, (byte) 0);
        builder.define(DATA_OWNER, "");
        builder.define(DATA_EXPIRES, 0L);
        builder.define(DATA_BODY, (byte) 0);
        builder.define(DATA_SCALE, 1.0F);
    }
    //?} else {
    /*@Override
    protected void defineSynchedData() {
        entityData.define(DATA_LIMB, (byte) 0);
        entityData.define(DATA_OWNER, "");
        entityData.define(DATA_EXPIRES, 0L);
        entityData.define(DATA_BODY, (byte) 0);
        entityData.define(DATA_SCALE, 1.0F);
    }
    *///?}

    /**
     * How high above the ground the middle of {@code limb} is once it lies on a side (blocks): half a
     * limb's 4 pixels, half a head's 8 and its hat layer.
     */
    public static float halfThickness(Limb limb) {
        return (limb.isHead() ? 4.5F : 2.0F) * Limb.PIXEL;
    }

    /** A head is bigger than a limb: its box follows the part it is (synced, set once). */
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return limb().isHead() ? HEAD_SIZE : super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_LIMB.equals(accessor)) refreshDimensions();
    }

    public Limb limb() {
        return Limb.values()[Mth.clamp(entityData.get(DATA_LIMB), 0, Limb.values().length - 1)];
    }

    /** What the body it was torn off is made of. */
    public BodyKind bodyKind() {
        return BodyKind.values()[Mth.clamp(entityData.get(DATA_BODY), 0, BodyKind.values().length - 1)];
    }

    /** How big it is drawn: its body's {@link LimbBodies#frameScale} (1 for a player). */
    public float scale() {
        return entityData.get(DATA_SCALE);
    }

    public UUID owner() {
        try {
            return UUID.fromString(entityData.get(DATA_OWNER));
        } catch (IllegalArgumentException e) {
            return NO_OWNER;
        }
    }

    /** How far it has sunk into the ground at the end of its time (blocks). */
    public float sink(float partialTick) {
        return LimbTuning.SINK_DEPTH * (float) Mth.smoothstep(Mth.clamp(1.0F - ticksLeft(partialTick) / LimbTuning.SINK_TICKS, 0.0F, 1.0F));
    }

    /** How far gone it is, from 0 (fresh) to 1 at the end of its time. */
    public float decay(float partialTick) {
        float lived = (tickCount + partialTick) / LimbTuning.DECAY_TICKS;
        return Mth.clamp(Math.min(lived, 1.0F - ticksLeft(partialTick) / LimbTuning.DECAY_TICKS), 0.0F, 1.0F);
    }

    private float ticksLeft(float partialTick) {
        return entityData.get(DATA_EXPIRES) - (level().getGameTime() + partialTick);
    }

    /**
     * How high its middle is drawn above its place (client), {@code halfSize} being half its box (blocks):
     * near the ground, raised as it turns so that no end of it goes through.
     */
    public float middleHeight(float partialTick, Vector3fc halfSize) {
        Quaternionf turn = orientation(partialTick, new Quaternionf());
        float reach = Math.abs(turn.transform(new Vector3f(1.0F, 0.0F, 0.0F)).y) * halfSize.x()
                + Math.abs(turn.transform(new Vector3f(0.0F, 1.0F, 0.0F)).y) * halfSize.y()
                + Math.abs(turn.transform(new Vector3f(0.0F, 0.0F, 1.0F)).y) * halfSize.z();
        return Math.max(reach - Mth.lerp(partialTick, previousClearance, clearance), Math.min(reach, halfThickness(limb()) * scale()));
    }

    /** How far its elbow or knee is bent, radians (client): limp, it gives in flight and as it lands. */
    public float bend(float partialTick) {
        return Mth.lerp(partialTick, previousBend, bend);
    }

    /** The way it goes, blocks per tick, a little late (client): what hangs from it trails behind. */
    public Vec3 drift(float partialTick) {
        return previousDrift.lerp(drift, partialTick);
    }

    /** Its turn for drawing, at {@code partialTick} (client); before its first tick, facing like the body it left. */
    public Quaternionf orientation(float partialTick, Quaternionf into) {
        if (!oriented) return into.rotationY((float) Math.toRadians(180.0F - getYRot()));
        return previousOrientation.slerp(orientation, partialTick, into);
    }

    /**
     * A move from the server, on a client: the frames go on from where they were (the whole tick's way
     * shifted with it, the shift drawn back as an offset that closes over the next ticks).
     */
    @Override
    public void setPos(double x, double y, double z) {
        if (ticked && !ticking && level().isClientSide()) {
            Vec3 moved = new Vec3(x - getX(), y - getY(), z - getZ());
            xo += moved.x;
            yo += moved.y;
            zo += moved.z;
            correctionBefore = correctionBefore.subtract(moved);
            correction = correction.subtract(moved);
        }
        super.setPos(x, y, z);
    }

    /** How far from its place it is drawn at {@code partialTick} (client): a server's correction closing. */
    public Vec3 drawnOffset(float partialTick) {
        return correctionBefore.lerp(correction, partialTick);
    }

    /**
     * On a client, as it shows up: it is drawn with its middle at {@code middle} and turned by {@code turn},
     * where the client had the limb while it was still on the body, and joins its own place over the next
     * ticks; {@code halfSize} is half its box (blocks).
     */
    public void goOnFrom(Vec3 middle, Quaternionfc turn, Vector3fc halfSize) {
        startTumbling(turn);
        correctionBefore = correction = middle.subtract(position()).subtract(0.0, middleHeight(1.0F, halfSize), 0.0);
    }

    /** Whether it lies still on the ground. */
    public boolean isResting() {
        return onGround() && getDeltaMovement().horizontalDistanceSqr() < 1.0E-4;
    }

    // --- Ticking ---

    @Override
    public void tick() {
        ticking = true;
        super.tick();
        if (!level().isClientSide() && level().getGameTime() >= entityData.get(DATA_EXPIRES)) {
            discard();
            return;
        }
        if (level().isClientSide()) {
            correctionBefore = correction;
            correction = correction.scale(LimbTuning.CORRECTION_KEPT);
        }
        xo = getX();
        yo = getY();
        zo = getZ();
        Vec3 before = getDeltaMovement().add(0.0, -LimbTuning.GRAVITY, 0.0);
        move(OWN_PHYSICS, before);
        Vec3 after = getDeltaMovement();
        // Moving zeroes what a block stopped: send it back off walls, bounce it off the ground.
        double x = before.x != 0.0 && after.x == 0.0 ? -before.x * LimbTuning.WALL_BOUNCE : before.x;
        double z = before.z != 0.0 && after.z == 0.0 ? -before.z * LimbTuning.WALL_BOUNCE : before.z;
        double y = before.y;
        boolean landed = verticalCollision && before.y < 0.0;
        if (landed) y = -before.y > LimbTuning.MIN_BOUNCE_SPEED ? -before.y * LimbTuning.BOUNCE : 0.0;
        else if (verticalCollision) y = 0.0;
        double friction = onGround() ? LimbTuning.GROUND_FRICTION : 1.0;
        setDeltaMovement(x * LimbTuning.AIR_DRAG * friction, y * LimbTuning.AIR_DRAG, z * LimbTuning.AIR_DRAG * friction);
        ticking = false;
        if (level().isClientSide()) {
            ticked = true;
            measureClearance();
            tumble(landed);
            flop(landed ? (float) -before.y : 0.0F);
            if (landed && -before.y > AUDIBLE_LANDING) landingSound(-before.y);
        } else if (landed && y != 0.0) {
            //? if >=26.1 {
            /*needsSync = true;
            *///?} else {
            hasImpulse = true;
            //?}
        }
    }

    /** Turns it for drawing: spinning in the air, settling flat on a side on the ground. */
    private void tumble(boolean landed) {
        if (!oriented) startTumbling(new Quaternionf().rotationY((float) Math.toRadians(180.0F - getYRot())));
        previousOrientation.set(orientation);
        if (landed) spin.mul(LimbTuning.GROUND_SPIN_KEPT);
        if (onGround()) {
            // It falls over onto a side as something heavy does: slowly at first, then rocking a little.
            Quaternionf left = lyingFlat().mul(new Quaternionf(orientation).conjugate()).normalize();
            if (left.w < 0.0F) left.set(-left.x, -left.y, -left.z, -left.w);
            float sine = (float) Math.sqrt(left.x * left.x + left.y * left.y + left.z * left.z);
            if (sine > 1.0E-5F) {
                float angle = 2.0F * (float) Math.atan2(sine, left.w);
                spin.add(new Vector3f(left.x, left.y, left.z).mul(LimbTuning.SETTLE_PULL * angle / sine));
            }
            spin.mul(LimbTuning.SETTLE_DAMPING);
        }
        float angle = spin.length();
        if (angle > 1.0E-4F) orientation.premul(new Quaternionf().rotationAxis(angle, spin.x / angle, spin.y / angle, spin.z / angle)).normalize();
    }

    /** How far the ground is below it, for {@link #middleHeight}. */
    private void measureClearance() {
        previousClearance = ticked && tickCount > 1 ? clearance : LimbTuning.GROUND_PROBE;
        if (onGround()) {
            clearance = 0.0F;
            return;
        }
        Vec3 from = position().add(0.0, 0.01, 0.0);
        BlockHitResult hit = level().clip(new ClipContext(from, from.add(0.0, -LimbTuning.GROUND_PROBE, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        clearance = hit.getType() == HitResult.Type.MISS ? LimbTuning.GROUND_PROBE : (float) Math.max(0.0, getY() - hit.getLocation().y);
    }

    /** Its elbow or knee gives, limp, more as it lands at {@code impact} (blocks per tick); what trails follows its motion. */
    private void flop(float impact) {
        previousDrift = drift;
        drift = drift.lerp(getDeltaMovement(), LimbTuning.DRIFT_FOLLOW);
        previousBend = bend;
        if (!isLimp()) return;
        RandomSource own = RandomSource.create(getId() * 31L);
        float rest = Mth.lerp(own.nextFloat(), LimbTuning.MIN_LIMP, LimbTuning.MAX_LIMP) * (bodyKind() == BodyKind.BONE ? LimbTuning.BONE_LIMP : 1.0F);
        bendSpeed = (bendSpeed + (rest - bend) * LimbTuning.LIMP_PULL + impact * LimbTuning.LIMP_IMPACT) * LimbTuning.LIMP_DAMPING;
        bend = Mth.clamp(bend + bendSpeed, 0.0F, LimbTuning.LIMP_LIMIT);
    }

    /** Whether it has an elbow or a knee that gives: not a head, nor a stick. */
    private boolean isLimp() {
        return !limb().isHead() && bodyKind() != BodyKind.WOOD;
    }

    private void landingSound(double speed) {
        SoundEvent sound = switch (bodyKind()) {
            case FLESH -> SoundEvents.SLIME_SQUISH_SMALL;
            case BONE -> SoundEvents.BONE_BLOCK_HIT;
            case WOOD -> SoundEvents.WOOD_HIT;
        };
        level().playLocalSound(getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, (float) Math.min(1.0, speed * 2.5), 0.7F + random.nextFloat() * 0.3F, false);
    }

    /** Turned so to begin with, it spins the way it flies, a little askew. */
    private void startTumbling(Quaternionfc turn) {
        oriented = true;
        RandomSource spinRandom = RandomSource.create(getId());
        Vec3 motion = getDeltaMovement();
        spin.set((float) motion.z, 0.0F, (float) -motion.x);
        if (spin.lengthSquared() < 1.0E-6F) spin.set(1.0F, 0.0F, 0.0F);
        spin.normalize().add(spinRandom.nextFloat() - 0.5F, spinRandom.nextFloat() - 0.5F, spinRandom.nextFloat() - 0.5F).normalize()
                .mul(Mth.lerp(spinRandom.nextFloat(), LimbTuning.MIN_SPIN, LimbTuning.MAX_SPIN));
        orientation.set(turn);
        previousOrientation.set(turn);
    }

    /** The nearest way to lie: the limb's axis turned level, then rolled about it onto its nearest side. */
    private Quaternionf lyingFlat() {
        Vector3f axis = orientation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Vector3f level = new Vector3f(axis.x, 0.0F, axis.z);
        if (level.lengthSquared() < 1.0E-4F) level.set((float) Math.cos(Math.toRadians(getYRot())), 0.0F, (float) Math.sin(Math.toRadians(getYRot())));
        level.normalize();
        Quaternionf flat = new Quaternionf().rotationTo(axis, level).mul(orientation);
        Vector3f down = new Vector3f(0.0F, -1.0F, 0.0F);
        Vector3f side = null;
        float best = -2.0F;
        // Bent, only its two flanks lie flat: the bend is in the plane of the ground.
        List<Vector3f> sides = isLimp() ? List.of(new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0))
                : List.of(new Vector3f(1, 0, 0), new Vector3f(-1, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 0, -1));
        for (Vector3f candidate : sides) {
            flat.transform(candidate);
            float dot = candidate.dot(down);
            if (dot > best) {
                best = dot;
                side = candidate;
            }
        }
        return new Quaternionf().rotationTo(side, down).mul(flat);
    }

    // --- Nothing else: no damage, no attacks, never saved (see ModContent) ---

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
    }

    //? if >=26.1 {
    /*@Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
    *///?} else {
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
    //?}
}
