package me.srrapero720.waterframes.common.block.entity;

import me.srrapero720.waterframes.common.integration.Resume;
import org.watermedia.integration.peer.Recovery;
import me.srrapero720.waterframes.WaterFramesClient;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.client.display.Display;
import me.srrapero720.waterframes.client.ui.screen.RemoteScreen;
import me.srrapero720.waterframes.common.block.DisplayBlock;
import me.srrapero720.waterframes.common.block.DisplayMenu;
import me.srrapero720.waterframes.common.block.data.DisplayCaps;
import me.srrapero720.waterframes.common.block.data.DisplayData;
import me.srrapero720.waterframes.common.block.data.types.PositionHorizontal;
import me.srrapero720.waterframes.common.block.data.types.PositionVertical;
import me.srrapero720.waterframes.common.network.ControlPacket;
import me.srrapero720.waterframes.common.network.DisplayNetwork;
import me.srrapero720.waterframes.common.network.packets.ActivePacket;
import me.srrapero720.waterframes.common.network.packets.LoopPacket;
import me.srrapero720.waterframes.common.network.packets.MediaSyncPacket;
import me.srrapero720.waterframes.common.network.packets.MutePacket;
import me.srrapero720.waterframes.common.network.packets.NextPacket;
import me.srrapero720.waterframes.common.network.packets.PausePacket;
import me.srrapero720.waterframes.common.network.packets.PositionPacket;
import me.srrapero720.waterframes.common.network.packets.PreviousPacket;
import me.srrapero720.waterframes.common.network.packets.SeekPacket;
import me.srrapero720.waterframes.common.network.packets.VolumePacket;
import me.srrapero720.waterframes.common.util.AlignedBox;
import me.srrapero720.waterframes.common.util.BoxCorner;
import me.srrapero720.waterframes.common.util.Facing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.watermedia.api.player.MRL;
import org.watermedia.api.player.MediaPlayer;
import org.watermedia.api.player.PlayerAPI;
import org.watermedia.api.player.ServerMediaPlayer;

import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * The one block entity behind every display. On the server it owns the media session: a
 * WaterMedia clock that keeps the timeline and whose snapshots it ships to the viewers. On the
 * client it owns the {@link Display}, the player that follows that session and draws it. Its one item slot lives on
 * the server only: an open {@link DisplayMenu} shows it to its viewer.
 */
public class DisplayTile extends BlockEntity implements Container {
    private static final Marker IT = MarkerManager.getMarker(DisplayTile.class.getSimpleName());
    // TICKS BETWEEN TWO SNAPSHOTS OF AN UNCHANGED CLOCK; IT COVERS A VIEWER THAT LOADED THE CHUNK IN BETWEEN
    private static final int SYNC_HEARTBEAT_TICKS = 20;
    /** How far the transport keys and a scroll over the seek bar jump, in milliseconds. */
    public static final long SKIP_MS = 5_000;
    /** Items the slot holds at once. */
    public static final int SLOT_LIMIT = 1;
    private static final String ITEM_KEY = "item";

    // A VIEWER REPORT SHORTER THAN THIS IS NOISE OR A FORGERY, NO MEDIA ENDS THAT FAST
    private static final long MIN_REPORT_MS = 100;
    // TICKS BETWEEN TWO RELOADS A TILE ASKS ON ITS OWN: A LINK THAT KEEPS COMING BACK STALE MUST NOT HAMMER ITS SITE
    private static final int RELOAD_COOLDOWN_TICKS = 1_200;

    // EVERY SERVER TILE WITH A LIVE SESSION, AND THE ONES THE PAUSE MENU FROZE; SERVER THREAD ONLY
    private static final Set<DisplayTile> SESSIONS = new HashSet<>();
    private static final Set<DisplayTile> HELD = new HashSet<>();

    public final DisplayData data = new DisplayData();
    public final DisplayCaps caps;
    public MRL mrl;
    public Display display;
    /** A settings screen is open on this display, so its player stays alive wherever the viewer stands. */
    public boolean watched;
    /** The text {@link #mrl} was asked with; a path resolves into another URI, so the URI cannot tell whether the media changed. */
    public String mrlUrl;
    // WHETHER THE LINK LAST ENDED IN A FAILURE, AND THE GAME TIME OF THE LAST RELOAD THE TILE ASKED ON ITS OWN
    private boolean mrlFailed;
    private long reloadedAt = -RELOAD_COOLDOWN_TICKS;
    private boolean released;
    // LAST SESSION SNAPSHOT HEARD ON THIS CLIENT, SO A PLAYER BORN BETWEEN TWO HEARTBEATS STARTS AT ONCE
    private byte[] pendingSync;

    // SERVER SIDE CLOCK: WATERMEDIA OWNS THE TIMELINE, THE TILE OWNS ITS LIFE AND CARRIES IT TO THE VIEWERS
    private ServerMediaPlayer clock;
    private String clockKey;
    private int clockRevision;
    private int clockHeartbeat;

    // COMPARATOR OUTPUT, DERIVED EVERY TICK ON THE SERVER AND NEVER SAVED
    private int analogRedstoneLevel;
    // THE SLOT, SAVED BUT NEVER SENT TO THE VIEWERS OF THE BLOCK
    private ItemStack item = ItemStack.EMPTY;

    public DisplayTile(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
        this.caps = ((DisplayBlock) state.getBlock()).caps;
        this.data.projectionDistance = this.caps.projectionDefault();
    }

    // ==========================================================================
    // PUBLIC API: SESSION
    // ==========================================================================

    /** Clock of this display's session, owned by the server and null while nothing plays. */
    public ServerMediaPlayer clock() {
        return this.clock;
    }

    /** Player following the session on this client, null until the media opens. */
    public MediaPlayer follower() {
        return this.display != null ? this.display.player() : null;
    }

    /** A viewer learned what the media is; only the first report counts, so a forged one cannot end a running session. */
    public void report(final long duration, final boolean live) {
        if (this.clock == null || this.clock.duration() > 0 || this.clock.live()) return;
        if (live) this.clock.live(true);
        else if (duration >= MIN_REPORT_MS) this.clock.syncDuration(duration);
    }

    /**
     * Sends the session back to the beginning. Media that did not change keeps its clock: a
     * fresh one would start counting revisions from zero, and every viewer already following
     * this display would read the new session as stale traffic and ignore it.
     */
    public void restartClock() {
        if (this.clock != null) this.clock.start();
    }

    /** Drops the session; the next tick opens a new one if the display still has media. */
    public void cleanClock() {
        SESSIONS.remove(this);
        HELD.remove(this);
        this.dropClock();
    }

    // THE NEXT CLOCK ANNOUNCES ITSELF ON ITS FIRST TICK, WHATEVER REVISION IT STARTS FROM
    private void dropClock() {
        Resume.drop(this, this.clock, this.clockKey);
        if (this.clock != null) this.clock.release();
        this.clock = null;
        this.clockKey = null;
        this.clockHeartbeat = SYNC_HEARTBEAT_TICKS;
    }

    // SHIPS THE CLOCK SNAPSHOT TO EVERY VIEWER OF THE CHUNK AND REMEMBERS WHICH REVISION THEY HEARD
    private void ship() {
        this.clockRevision = this.clock.revision();
        this.clockHeartbeat = 0;
        DisplayNetwork.sendChunk((ServerLevel) this.level, this.getBlockPos(), new MediaSyncPacket(this.getBlockPos(), this.clock.snapshot()));
    }

    /**
     * Freezes every running session while the singleplayer pause menu freezes the ticks, since the clocks run
     * on wall time, and lets exactly those go again afterwards. Both snapshots ship from here: a display in a
     * loaded chunk outside simulation distance never ticks, so it would otherwise stay frozen.
     */
    public static void holdSessions(final boolean hold) {
        if (hold) {
            for (final DisplayTile tile: SESSIONS) {
                if (!tile.clock.pause(true)) continue;
                HELD.add(tile);
                tile.ship();
            }
            return;
        }
        for (final DisplayTile tile: HELD) {
            if (SESSIONS.contains(tile) && !tile.data.paused && tile.data.active && tile.clock.pause(false)) tile.ship();
        }
        HELD.clear();
    }

    /** Releases every session of a level going away; the tiles themselves may never hear about it. */
    public static void close(final Level level) {
        for (final Iterator<DisplayTile> it = SESSIONS.iterator(); it.hasNext();) {
            final DisplayTile tile = it.next();
            if (tile.level != level) continue;
            it.remove();
            HELD.remove(tile);
            tile.dropClock();
        }
    }

    // ==========================================================================
    // PUBLIC API: CLIENT DISPLAY
    // ==========================================================================

    public Display requestDisplay() {
        Resume.retry(this, this.mrlFailed);
        if (this.data.active && this.mrl != null && java.util.Objects.equals(this.mrlUrl, this.data.getUrl()) && Recovery.stalled(this.follower())) this.reload();
        // WITHOUT A URL THE MRL MUST GO TOO: KEEPING IT MADE THE TILE REBUILD A PLAYER FROM THE
        // STALE MEDIA ON EVERY TICK AND RELEASE IT ON THE NEXT ONE
        final String url = this.data.getUrl();
        if (this.released || !this.data.active || url == null || url.isEmpty()) {
            this.cleanDisplay();
            this.mrl = null;
            return null;
        }

        // A DISPLAY NOBODY SEES OR HEARS FROM HERE HOLDS NO PLAYER AND ASKS ITS SITE NOTHING. THE SESSION CLOCK LIVES ON
        // THE SERVER, SO THE PLAYER OPENED ON THE WAY BACK LANDS WHERE THE MEDIA IS BY THEN
        if (!this.watched && !Display.reaches(this, this.display != null)) {
            this.cleanDisplay();
            return null;
        }

        if (this.mrl == null || !url.equals(this.mrlUrl)) {
            this.mrl = PlayerAPI.mrl(url);
            this.mrlUrl = url;
            this.mrlFailed = false;
            this.reloadedAt = -RELOAD_COOLDOWN_TICKS;
            this.cleanDisplay();
        }

        // A LINK THAT WENT STALE IS ASKED AGAIN, BEFORE ITS PLAYER OPENS OR ONCE THE PLAYER BROKE ON IT, AND NO MORE THAN
        // ONCE PER COOLDOWN. A FAILED ONE WAITS FOR A RELOAD BY HAND, ALSO AFTER WATERMEDIA FORGOT IT: THE SITE SAID NO
        final MRL.Status status = this.mrl.status();
        if (status.failed()) this.mrlFailed = true;
        else if (status.loaded()) this.mrlFailed = false;
        final boolean cooled = this.level.getGameTime() - this.reloadedAt >= RELOAD_COOLDOWN_TICKS;
        final boolean stale = status == MRL.Status.EXPIRED || status == MRL.Status.FORGOTTEN && !this.mrlFailed;
        if (stale && cooled && (this.display == null || this.display.isBroken())) {
            this.reloadedAt = this.level.getGameTime();
            this.reload();
        }

        // ONE MEDIA HOLDS SEVERAL SOURCES AND THE AUDIO ENGINE IS BUILT WITH THE PLAYER, SO MOVING TO ANOTHER SOURCE OR
        // AUDIO MODE IS A NEW PLAYER JUST THE SAME
        if (this.display != null && this.display.stale()) this.cleanDisplay();

        // A LINK STILL EXPIRED RIGHT AFTER BEING ASKED AGAIN IS AS FRESH AS IT GETS (THIS CLOCK RUNS AHEAD OF THE
        // SITE'S): IT PLAYS AS IT IS INSTEAD OF BEING ASKED FOREVER
        if (this.display == null && (this.mrl.status().loaded() || status == MRL.Status.EXPIRED && !cooled)) {
            this.display = new Display(this);
            // A SNAPSHOT HEARD BEFORE THE PLAYER EXISTED IS ITS ONLY WAY TO START BEFORE THE NEXT HEARTBEAT
            final MediaPlayer follower = this.display.player();
            if (follower != null && this.pendingSync != null) follower.sync(ByteBuffer.wrap(this.pendingSync));
        }
        return this.display;
    }

    /** Feeds a session snapshot to the follower, or keeps it for the player the next tick opens. */
    public void sync(final byte[] payload) {
        this.pendingSync = payload;
        final MediaPlayer follower = this.follower();
        if (follower != null) follower.sync(ByteBuffer.wrap(payload));
    }

    public void cleanDisplay() {
        if (this.display != null) {
            this.display.release();
            this.display = null;
        }
    }

    /** Refetches the media and drops the player, so the next tick rebuilds it from the fresh sources. */
    public void reload() {
        // THE ACTIVE HANDLE COMES BACK: A FORGOTTEN MRL IS REPLACED BY A FRESH ONE
        if (this.mrl != null) this.mrl = this.mrl.reload();
        this.cleanDisplay();
    }

    /** Opens the remote screen of this display. Client-only: no server caller ever links its body. */
    public void openRemote() {
        WaterFramesClient.openScreen(this, RemoteScreen::new);
    }

    // ==========================================================================
    // PUBLIC API: CONTROLS
    // ==========================================================================

    public void setActive(final boolean clientSide, final boolean active) { this.send(clientSide, new ActivePacket(this.getBlockPos(), active)); }
    public void setMute(final boolean clientSide, final boolean muted) { this.send(clientSide, new MutePacket(this.getBlockPos(), muted)); }
    public void setPause(final boolean clientSide, final boolean paused) { this.send(clientSide, new PausePacket(this.getBlockPos(), paused, false)); }
    public void setStop(final boolean clientSide) { this.send(clientSide, new PausePacket(this.getBlockPos(), true, true)); }
    public void volumeUp(final boolean clientSide) { this.send(clientSide, new VolumePacket(this.getBlockPos(), this.data.volume + 5)); }
    public void volumeDown(final boolean clientSide) { this.send(clientSide, new VolumePacket(this.getBlockPos(), this.data.volume - 5)); }
    public void nextUrl(final boolean clientSide) { this.send(clientSide, new NextPacket(this.getBlockPos())); }
    public void prevUrl(final boolean clientSide) { this.send(clientSide, new PreviousPacket(this.getBlockPos())); }
    public void loop(final boolean clientSide, final boolean loop) { this.send(clientSide, new LoopPacket(this.getBlockPos(), loop)); }
    public void seek(final boolean clientSide, final long time) { this.send(clientSide, new SeekPacket(this.getBlockPos(), time, false)); }
    public void skip(final boolean clientSide, final long delta) { this.send(clientSide, new SeekPacket(this.getBlockPos(), delta, true)); }

    public void position(final boolean clientSide, final PositionHorizontal horizontal, final PositionVertical vertical) {
        this.send(clientSide, new PositionPacket(this.getBlockPos(), horizontal, vertical));
    }

    // FROM THE CLIENT THE COMMAND TRAVELS TO THE SERVER, WHICH APPLIES IT AND ECHOES IT TO THE
    // CHUNK; FROM THE SERVER IT IS APPLIED HERE AND PUSHED TO THE VIEWERS DIRECTLY
    private void send(final boolean clientSide, final ControlPacket packet) {
        if (clientSide) DisplayNetwork.sendServer(packet);
        else DisplayNetwork.sendClient(packet, this);
    }

    // ==========================================================================
    // PUBLIC API: BLOCK STATE
    // ==========================================================================

    public int getAnalogOutput() { return this.analogRedstoneLevel; }
    public boolean isClient() { return this.level != null && this.level.isClientSide; }
    public boolean isServer() { return this.level != null && !this.level.isClientSide; }
    public DisplayBlock getDisplayBlock() { return (DisplayBlock) this.getBlockState().getBlock(); }
    public Direction getDirection() { return this.getBlockState().getValue(this.caps.facing()); }
    public Direction getAttachedFace() { return this.getBlockState().getValue(DisplayBlock.ATTACHED_FACE); }
    public boolean isPowered() { return this.getBlockState().getValue(DisplayBlock.POWERED); }
    public boolean canHideModel() { return this.caps.hideModel(); }
    public boolean isVisible() { return !this.caps.hideModel() || this.getBlockState().getValue(DisplayBlock.VISIBLE); }

    public void setVisibility(final boolean visible) {
        // A LEGACY LOAD REACHES HERE BEFORE THE TILE HAS A LEVEL; THE STATE IS WRITTEN ONCE IT IS PLACED
        if (!this.caps.hideModel() || this.level == null) return;
        this.level.setBlock(this.getBlockPos(), this.getBlockState().setValue(DisplayBlock.VISIBLE, visible), DisplayBlock.UPDATE_CLIENTS);
    }

    public AlignedBox getRenderBox() {
        return this.caps.box(this, this.getDirection(), this.getAttachedFace());
    }

    /** World bounds of the picture as it is drawn: the render box, grown the way the renderer grows it and turned by the display rotation. */
    public AABB renderBounds() {
        final AlignedBox box = this.getRenderBox();
        final Facing facing = Facing.of(this.caps.invertedFace(this) ? this.getDirection().getOpposite() : this.getDirection());
        // THE RENDERER PUSHES THE PICTURE OFF ITS BOX BY THIS MUCH, TOWARDS ONE SIDE OR THE OTHER DEPENDING ON THE KIND
        box.min(facing.axis, box.min(facing.axis) - this.caps.growSize());
        box.max(facing.axis, box.max(facing.axis) + this.caps.growSize());
        final BlockPos pos = this.getBlockPos();
        if (this.data.rotation == 0) return box.aabb(pos);

        // THE PICTURE TURNS AROUND THE BLOCK CENTRE ON ITS FACING, WITH THE VERY QUATERNION THE RENDERER USES: THE BOUNDS
        // ARE THOSE OF THE EIGHT TURNED CORNERS, OR THE FRUSTUM WOULD CULL A TURNED PICTURE BY ITS UNTURNED BOX
        final Quaternionf turn = facing.rotation((float) Math.toRadians(-this.data.rotation));
        final Vector3f corner = new Vector3f();
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        for (final BoxCorner it: BoxCorner.VALUES) {
            corner.set(box.edge(it.x) - 0.5f, box.edge(it.y) - 0.5f, box.edge(it.z) - 0.5f).rotate(turn);
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(pos.getX() + 0.5 + minX, pos.getY() + 0.5 + minY, pos.getZ() + 0.5 + minZ, pos.getX() + 0.5 + maxX, pos.getY() + 0.5 + maxY, pos.getZ() + 0.5 + maxZ);
    }

    /** Pushes the data to disk and to every client watching the block. */
    public void setDirty() {
        if (this.level == null) return;
        this.level.blockEntityChanged(this.getBlockPos());
        this.level.sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), DisplayBlock.UPDATE_ALL);
    }

    // THE ONE SLOT, AS A VANILLA CONTAINER: HOPPERS AND PIPES OF BOTH LOADERS USE IT THROUGH HERE
    @Override public int getContainerSize() { return 1; }
    @Override public boolean isEmpty() { return this.item.isEmpty(); }
    @Override public ItemStack getItem(final int slot) { return this.item; }
    @Override public int getMaxStackSize() { return SLOT_LIMIT; }
    // AN EMPTY SLOT ONLY: VANILLA HOPPERS MERGE UP TO THE STACK SIZE OF THE ITEM, NOT THE LIMIT OF THE CONTAINER
    @Override public boolean canPlaceItem(final int slot, final ItemStack stack) { return this.item.isEmpty() && stack.is(WaterFrames.DISPLAY_ITEMS); }
    @Override public boolean stillValid(final Player player) { return Container.stillValidBlockEntity(this, player); }

    @Override
    public ItemStack removeItem(final int slot, final int amount) {
        final ItemStack taken = this.item.split(amount);
        if (!taken.isEmpty()) this.setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(final int slot) {
        final ItemStack taken = this.item;
        this.item = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void setItem(final int slot, final ItemStack stack) {
        this.item = stack;
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    @Override
    public void clearContent() {
        this.item = ItemStack.EMPTY;
        this.setChanged();
    }

    // ==========================================================================
    // TICK
    // ==========================================================================

    public void tick() {
        Resume.tick(this, this.clock, this.clockKey);
        if (this.isServer()) {
            this.requestClock();
            // A PLAYLIST THAT IS NOT LOOPING MOVES ON WHEN THE CLOCK REACHES THE END; THE NEXT ENTRY
            // MAY WELL BE THE SAME URL, AND IT STILL HAS TO START OVER
            if (this.clock != null && this.clock.ended() && !this.data.loop && this.data.nextUrl()) {
                this.restartClock();
                this.setDirty();
            }

            // THE COMPARATOR SIGNAL READS THE SESSION CLOCK, THE ONE THAT KNOWS HOW FAR THE MEDIA GOT, 1..15 OVER ITS LENGTH
            final long duration = this.clock != null && this.data.active ? this.clock.duration() : 0;
            final int redstoneLevel = duration <= 0 ? 0 : Math.round((this.clock.time() / (float) duration) * (BlockStateProperties.MAX_LEVEL_15 - 1)) + 1;
            if (this.analogRedstoneLevel != redstoneLevel) {
                this.analogRedstoneLevel = redstoneLevel;
                this.level.updateNeighborsAt(this.getBlockPos(), this.getBlockState().getBlock());
            }

            // LIGHT FOLLOWS THE BRIGHTNESS WHILE ENABLED AND GOES OUT THE TICK IT IS SWITCHED OFF. IT IS BLOCK STATE: THE
            // STATE CHANGE RELIGHTS THE BLOCK ON EVERY SIDE, AND ONLY A CHANGE IS WRITTEN, SO NO CHUNK UPDATE IS SPAMMED
            final boolean lit = WaterFramesConfig.forceLightOnPlay() || WaterFramesConfig.useLightOnPlay() && this.data.lit;
            final int light = lit && this.data.active && this.data.hasUrl() ? (int) ((this.data.brightness / 255f) * this.level.getMaxLightLevel()) : 0;
            final BlockState state = this.getBlockState();
            if (state.getValue(DisplayBlock.LIGHT) != light) this.level.setBlock(this.getBlockPos(), state.setValue(DisplayBlock.LIGHT, light), DisplayBlock.UPDATE_CLIENTS | DisplayBlock.UPDATE_KNOWN_SHAPE);
        }

        if (this.isClient()) {
            final Display display = this.requestDisplay();
            if (display != null && display.canTick()) display.tick();
        }
    }

    // KEEPS THE SESSION CLOCK POINTED AT WHAT THE DISPLAY PLAYS. A CLOCK LATCHES THE FIRST DURATION IT IS TOLD FOR
    // ITS WHOLE LIFE, SO NEW MEDIA MEANS A NEW INSTANCE, AND TWO SOURCES OF ONE MEDIA ARE TWO MEDIA FOR TIME
    private void requestClock() {
        final String url = this.data.getUrl();
        if (url == null || url.isEmpty()) {
            this.cleanClock();
            return;
        }

        final String key = url + '#' + this.data.getSource();
        if (!key.equals(this.clockKey)) {
            this.cleanClock();
            this.clockKey = key;
            this.clock = PlayerAPI.serverPlayer();
            this.clock.repeat(this.data.loop);
            this.clock.start();
            Resume.restore(this, this.clock);
            SESSIONS.add(this);
            WaterFrames.LOGGER.debug(IT, "Opened media session at {} on {}", this.getBlockPos(), key);
        }

        // A PAUSED OR SWITCHED OFF DISPLAY HOLDS ITS SESSION INSTEAD OF LOSING IT, AND THE POSITION
        // WITH IT; STOPPED AND ENDED CLOCKS ARE LEFT ALONE, THEY ARE NOT WAITING FOR ANYTHING
        final boolean hold = this.data.paused || !this.data.active;
        if (hold && this.clock.playing()) this.clock.pause(true);
        else if (!hold && this.clock.paused()) this.clock.pause(false);
        // THE RATE IS SESSION STATE: THE CLOCK RUNS AT IT AND EVERY FOLLOWER ADOPTS IT FROM THE SNAPSHOT (A LIVE CLOCK REFUSES)
        if (this.clock.speed() != this.data.speed) this.clock.speed(this.data.speed);

        // THE VIEWERS FOLLOW SNAPSHOTS: EVERY STATE CHANGE SHIPS AT ONCE AND A STEADY CLOCK REPEATS
        // ITSELF ON THE HEARTBEAT, SINCE THE FOLLOWERS EXTRAPOLATE THE TIME ON THEIR OWN IN BETWEEN
        this.clockHeartbeat++;
        if (this.clock.revision() != this.clockRevision || this.clockHeartbeat >= SYNC_HEARTBEAT_TICKS) this.ship();
    }

    // ==========================================================================
    // LIFECYCLE AND PERSISTENCE
    // ==========================================================================

    // A CHUNK UNLOAD COMES THROUGH HERE TOO: LevelChunk.clearAllBlockEntities REMOVES EVERY TILE IT HOLDS
    @Override
    public void setRemoved() {
        this.release();
        super.setRemoved();
    }

    private void release() {
        if (this.isClient()) {
            this.cleanDisplay();
            this.released = true;
        }
        this.cleanClock();
    }

    @Override
    protected void saveAdditional(final CompoundTag nbt, final HolderLookup.Provider registries) {
        this.data.save(nbt, this);
        nbt.put(ITEM_KEY, this.item.saveOptional(registries));
        super.saveAdditional(nbt, registries);
        Resume.write(this, this.clock, this.clockKey, nbt);
    }

    @Override
    protected void loadAdditional(final CompoundTag nbt, final HolderLookup.Provider registries) {
        final String before = this.data.getUrl() + '#' + this.data.getSource();
        this.data.load(nbt, this);
        // NEW MEDIA MEANS A NEW SESSION: A SNAPSHOT HEARD FOR THE OLD ONE MUST NOT START THE NEXT PLAYER. THE
        // SERVER SENDS THIS DATA BEFORE THE NEW CLOCK SPEAKS, SO WHAT ARRIVES AFTERWARDS IS THE RIGHT SNAPSHOT
        if (!before.equals(this.data.getUrl() + '#' + this.data.getSource())) this.pendingSync = null;
        this.item = ItemStack.parseOptional(registries, nbt.getCompound(ITEM_KEY));
        super.loadAdditional(nbt, registries);
        Resume.read(this, nbt);
    }

    // DATA COPIED ONTO THE ITEM NEVER PASSED THE SAVE GATE: ONLY AN OPERATOR MAY PLACE A DISPLAY THAT BRINGS ITS OWN
    @Override
    public boolean onlyOpCanSetNbt() {
        return true;
    }

    // THE DATA TRAVELS TO THE CLIENT, WHICH ONLY LOADS IT: A RENDER-ONLY LEVEL (CREATE CONTRAPTIONS) CANNOT TAKE A
    // DIRTY MARK, AND A CLIENT HAS NOTHING TO BROADCAST. THE SLOT STAYS BEHIND, AN OPEN MENU SYNCS IT TO ITS VIEWER
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = super.saveWithFullMetadata(registries);
        tag.remove(ITEM_KEY);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
