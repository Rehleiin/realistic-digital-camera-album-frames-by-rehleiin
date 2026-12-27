package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.print.Print;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A photo in a raised frame that stands, or an album that lies on a table, a shelf or the floor. */
public class StandingEntity extends Entity {
    /** Turns happen in this many steps for a full circle. */
    public static final int TURNS = 16;

    /** How an album can lie: on top of two other books, on its own, or open at its first two photos. */
    public enum Look {
        STACK(12.0F, 7.5F, 12.0F), CLOSED(8.0F, 3.0F, 11.0F), OPEN(15.0F, 1.75F, 11.0F);

        private static final Look[] ALL = values();
        /** Size in pixels. */
        final float width;
        final float height;
        final float depth;

        Look(float width, float height, float depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
        }

        Look next() {
            return ALL[(ordinal() + 1) % ALL.length];
        }
    }

    /** Opens the window to choose the part of the photo, set by the client. */
    public static Consumer<StandingEntity> adjustScreen = entity -> { };

    private static final EntityDataAccessor<ItemStack> DATA_ITEM =
            SynchedEntityData.defineId(StandingEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_TURN =
            SynchedEntityData.defineId(StandingEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOOK =
            SynchedEntityData.defineId(StandingEntity.class, EntityDataSerializers.INT);
    private static final double REACH = 8.0;
    private static final int CHECK_EVERY = 20;

    /** The block it was put on. */
    private BlockPos support = BlockPos.ZERO;

    public StandingEntity(EntityType<? extends StandingEntity> type, Level level) {
        super(type, level);
    }

    /** Puts one of the held items onto the top of the clicked block. */
    static InteractionResult place(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos support = context.getClickedPos();
        if (player != null && !player.mayUseItemAt(support.above(), Direction.UP, stack)) {
            return InteractionResult.FAIL;
        }
        StandingEntity entity = new StandingEntity(RealCameraAlbum.STANDING, level);
        entity.support = support;
        entity.entityData.set(DATA_TURN, Math.floorMod(Math.round((context.getRotation() + 180.0F) * TURNS / 360.0F), TURNS));
        entity.setItem(stack.copyWithCount(1));
        Vec3 hit = context.getClickLocation();
        entity.setPos(Math.round(hit.x * 16.0) / 16.0, hit.y, Math.round(hit.z * 16.0) / 16.0);
        if (!entity.hasRoom()) {
            if (player != null && level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("item.realcamera_album.standing.no_room"));
            }
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            level.addFreshEntity(entity);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, entity.position());
            entity.playSound(entity.isAlbum() ? SoundEvents.BOOK_PUT : SoundEvents.ITEM_FRAME_PLACE, 1.0F, 1.0F);
        }
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    /** The part of a print that decides whether it can stand: only our frames have a leg. */
    static boolean canStand(Print print) {
        return print != null && PhotoFrames.materialOf(print.frame()) != null;
    }

    public ItemStack getItem() {
        return entityData.get(DATA_ITEM);
    }

    /** Always pass a new stack, a changed old one would not reach the client. */
    void setItem(ItemStack stack) {
        entityData.set(DATA_ITEM, stack);
    }

    public boolean isAlbum() {
        return getItem().is(RealCameraAlbum.PHOTO_ALBUM);
    }

    public Print print() {
        return getItem().get(PhotoMode.PRINT);
    }

    public Cutout cutout() {
        return getItem().getOrDefault(RealCameraAlbum.CUTOUT, Cutout.WHOLE);
    }

    public boolean glows() {
        return isAlbum() ? GlowInk.glows(getItem()) : PhotoFrames.glows(getItem());
    }

    public int turn() {
        return entityData.get(DATA_TURN);
    }

    void adjust(Player player, Cutout cutout, int turn) {
        if (isAlbum() || player.isSpectator() || !player.mayBuild() || !inReach(player)) {
            return;
        }
        if (!cutout.equals(cutout())) {
            ItemStack changed = getItem().copy();
            if (cutout.equals(Cutout.WHOLE)) {
                changed.remove(RealCameraAlbum.CUTOUT);
            } else {
                changed.set(RealCameraAlbum.CUTOUT, cutout);
            }
            setItem(changed);
        }
        int step = Math.floorMod(turn, TURNS);
        if (step != turn()) {
            entityData.set(DATA_TURN, step);
            playSound(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.0F, 1.0F);
        }
    }

    /** Where the front looks, in degrees like an entity's yaw. */
    public float facing() {
        return entityData.get(DATA_TURN) * 360.0F / TURNS;
    }

    public Look look() {
        return Look.ALL[Math.floorMod(entityData.get(DATA_LOOK), Look.ALL.length)];
    }

    /** Prints stand smaller than they hang, so the smallest fits on a bedside table. */
    public static float scale(Print print) {
        if (print.size() == 0) {
            // XS is already only half a block.
            return 0.75F;
        }
        return (0.25F + 0.375F * print.size()) / print.size();
    }

    boolean inReach(Player player) {
        return !isRemoved() && player.level() == level() && player.distanceToSqr(this) < REACH * REACH;
    }

    private boolean hasRoom() {
        return level().noCollision(this, getBoundingBox().deflate(0.0625))
                && level().getEntitiesOfClass(StandingEntity.class, getBoundingBox().deflate(0.1)).isEmpty();
    }

    private boolean isSupported() {
        if (!level().isLoaded(support)) {
            return true;
        }
        Vec3 below = position().subtract(Vec3.atLowerCornerOf(support));
        return level().getBlockState(support).getShape(level(), support).toAabbs().stream()
                .anyMatch(box -> box.inflate(0.07).contains(below));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
        builder.define(DATA_TURN, 0);
        builder.define(DATA_LOOK, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_ITEM.equals(accessor) || DATA_TURN.equals(accessor) || DATA_LOOK.equals(accessor)) {
            setBoundingBox(makeBoundingBox());
        }
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        Print print = print();
        Look look = look();
        float width = look.width / 16.0F;
        float height = look.height / 16.0F;
        float depth = look.depth / 16.0F;
        if (print != null) {
            width = cutout().width(print) * scale(print);
            height = cutout().height(print) * scale(print);
            depth = 0.125F + 0.4F * height;
        }
        float angle = facing() * Mth.DEG_TO_RAD;
        double x = (Math.abs(Math.cos(angle)) * width + Math.abs(Math.sin(angle)) * depth) / 2.0;
        double z = (Math.abs(Math.sin(angle)) * width + Math.abs(Math.cos(angle)) * depth) / 2.0;
        return new AABB(at.x - x, at.y, at.z - z, at.x + x, at.y + height, at.z + z);
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && (tickCount + getId()) % CHECK_EVERY == 0 && !isSupported()) {
            takeDown(server, null);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        ItemStack inked = player.mayBuild() ? GlowInk.apply(held, getItem()) : null;
        if (inked != null) {
            if (!level().isClientSide()) {
                setItem(inked);
                GlowInk.use(player, held, this);
            }
            return InteractionResult.SUCCESS;
        }
        if (isAlbum() && !player.isSecondaryUseActive()) {
            if (player instanceof ServerPlayer server) {
                AlbumItem.open(server, AlbumMenu.standing(this), getItem().getHoverName());
            }
            return InteractionResult.SUCCESS;
        }
        if (!player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (isAlbum()) {
            if (!level().isClientSide()) {
                entityData.set(DATA_LOOK, look().next().ordinal());
                playSound(SoundEvents.BOOK_PUT, 1.0F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive()) {
            if (level().isClientSide()) {
                adjustScreen.accept(this);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level().isClientSide()) {
            entityData.set(DATA_TURN, (turn() + 1) % TURNS);
            playSound(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return attacker instanceof Player player && !player.mayBuild();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isRemoved() || isInvulnerableToBase(source)) {
            return false;
        }
        takeDown(level, source.getEntity());
        return true;
    }

    private void takeDown(ServerLevel level, Entity by) {
        ItemStack stack = getItem();
        boolean creative = by instanceof Player player && player.hasInfiniteMaterials();
        // An album with memories in it is never thrown away, not even in creative mode.
        boolean keep = !creative || !AlbumPage.pages(stack).isEmpty();
        playSound(SoundEvents.ITEM_FRAME_BREAK, 1.0F, 1.0F);
        if (keep && !stack.isEmpty() && level.getGameRules().get(GameRules.ENTITY_DROPS)) {
            spawnAtLocation(level, stack.copy());
        }
        discard();
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return PhotoFrames.isIndestructible(print()) || super.ignoreExplosion(explosion);
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return getItem().copy();
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (!getItem().isEmpty()) {
            output.store("Item", ItemStack.CODEC, getItem());
        }
        output.putInt("Turn", entityData.get(DATA_TURN));
        output.putInt("Look", look().ordinal());
        output.store("Support", BlockPos.CODEC, support);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        setItem(input.read("Item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        entityData.set(DATA_TURN, Math.floorMod(input.getIntOr("Turn", 0), TURNS));
        entityData.set(DATA_LOOK, input.getIntOr("Look", 0));
        support = input.read("Support", BlockPos.CODEC).orElse(blockPosition().below());
    }
}
