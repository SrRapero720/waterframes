package me.srrapero720.waterframes;

import me.srrapero720.waterconfig.ConfigGroup;
import me.srrapero720.waterconfig.ConfigSpec;
import me.srrapero720.waterconfig.WaterConfig;
import me.srrapero720.waterconfig.api.IConfigField;
import me.srrapero720.waterconfig.api.annotations.Comment;
import me.srrapero720.waterconfig.api.annotations.ListConditions;
import me.srrapero720.waterconfig.api.annotations.NumberConditions;
import me.srrapero720.waterconfig.api.annotations.Spec;
import me.srrapero720.waterframes.common.block.DisplayBlock;
import me.srrapero720.waterframes.common.block.entity.DisplayTile;
import me.srrapero720.waterframes.common.item.RemoteControl;
import me.srrapero720.waterframes.common.network.packets.ConfigSyncPacket;
import me.srrapero720.waterframes.platform.Permission;
import me.srrapero720.waterframes.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import java.net.IDN;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import static me.srrapero720.waterframes.WaterFrames.LOGGER;

/**
 * Settings of WaterFrames, kept by WaterConfig in {@code config/waterframes-server.toml} and
 * {@code config/waterframes-client.toml}. The server values rule every display: a client joining a remote
 * server takes that server's values for as long as it stays, then gets its own back. The client file never
 * leaves its machine.
 */
public final class WaterFramesConfig {
    private static final Marker IT = MarkerManager.getMarker(WaterFramesConfig.class.getSimpleName());
    // NO HOST HOLDS A NEWLINE (SEE host), SO IT SEPARATES THE ENTRIES OF A LIST ON THE WIRE
    private static final String SEPARATOR = "\n";

    // HOSTS
    // LABELS OF LETTERS, DIGITS, HYPHENS AND UNDERSCORES THAT NEVER START OR END WITH A HYPHEN; ONE LABEL IS A MACHINE NAME
    private static final Pattern HOST_NAME = Pattern.compile("^(?=.{1,253}$)(?!-)[a-z0-9_-]{1,63}(?<!-)(\\.(?!-)[a-z0-9_-]{1,63}(?<!-))*$");
    // A NAME ENDING IN A NUMBER IS AN ADDRESS IN DISGUISE (127.1, 2130706433, 0x7f.1): THE NETWORK STACKS READ IT AS ONE
    private static final Pattern HOST_DISGUISED = Pattern.compile("^(.*\\.)?(0x[0-9a-f]*|[0-9]+)$");
    private static final Pattern HOST_IPV4 = Pattern.compile("^((25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])\\.){3}(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])$");
    private static final Pattern HOST_IPV6 = Pattern.compile("^[0-9a-f:.]+$");
    private static final Pattern AUTHORITY_PORT = Pattern.compile(":[0-9]*$");

    private static final String[] WHITELIST = new String[] {
            "imgur.com",
            "gyazo.com",
            "prntscr.com",
            "tinypic.com",
            "puu.sh",
            "pinimg.com",
            "photobucket.com",
            "staticflickr.com",
            "flic.kr",
            "tenor.co",
            "tenor.com",
            "gfycat.com",
            "giphy.com",
            "gph.is",
            "gifbin.com",
            "i.redd.it",
            "media.tumblr.com",
            "twimg.com",
            "githubusercontent.com",
            "googleusercontent.com",
            "googleapis.com",
            "wikimedia.org",
            "ytimg.com",
            "youtube.com",
            "youtu.be",
            "twitch.tv",
            "twitter.com",
            "x.com",
            "soundcloud.com",
            "kick.com",
            "streamable.com",
            "srrapero720.me",
            "fbcdn.net",
            "drive.google.com",
    };

    // NULL WHEN THE FILE FAILED TO LOAD: THE DEFAULTS STAY IN FORCE AND NOTHING IS SAVED
    private static ConfigSpec serverSpec;
    private static ConfigSpec clientSpec;
    // THE LOCAL SERVER VALUES SET ASIDE WHILE A REMOTE SERVER'S ARE IN FORCE; CLIENT THREAD ONLY
    private static Map<String, String> local;
    // THE WHITELIST IN CANONICAL FORM: ONE IMMUTABLE SNAPSHOT, SINCE THE SERVER AND THE CLIENT THREAD BOTH ASK
    private static volatile Sites sites;

    private WaterFramesConfig() {}

    // ==========================================================================
    // SPECS: WATERCONFIG WRITES THE PUBLIC FIELDS, THE GETTERS BELOW READ THEM
    // ==========================================================================

    /** Values decided by the server and synced to every client. */
    @Spec(value = "waterframes-server", format = WaterConfig.FORMAT_TOML)
    public static final class Server {
        @Spec.Field
        @Comment("All configurations about rendering")
        public static final Rendering rendering = new Rendering();

        @Spec.Field
        @Comment("Configuration related to multimedia sources like Videos or Music")
        public static final Multimedia multimedia = new Multimedia();

        @Spec.Field
        @Comment("Configuration related to interactions with vanilla and modded features")
        public static final Behavior behavior = new Behavior();

        @Spec.Field
        @Comment("Configuration related to remote control")
        public static final Remote remote = new Remote();

        @Spec.Field
        @Comment("Configurations related to permissions")
        public static final Permissions permissions = new Permissions();

        private Server() {}

        @Spec(value = "rendering", disableStatic = true)
        public static final class Rendering {
            @Spec.Field(suffix = "blocks")
            @Comment("Width limit of displays in blocks")
            @NumberConditions(minDouble = 1, maxDouble = 256)
            public double maxWidth = 40;

            @Spec.Field(suffix = "blocks")
            @Comment("Height limit of displays in blocks")
            @NumberConditions(minDouble = 1, maxDouble = 256)
            public double maxHeight = 40;

            @Spec.Field(suffix = "blocks")
            @Comment("Max Radius of rendering distance in blocks")
            @NumberConditions(minInt = 4, maxInt = 512)
            public int maxRenderDistance = 64;

            @Spec.Field(suffix = "blocks")
            @Comment("Max distance of projections in blocks")
            @NumberConditions(minDouble = 4, maxDouble = 512)
            public double maxProjectionDistance = 64;

            @Spec.Field
            @Comment("Enables media processing and rendering, disabling it will not render nothing, you can still hear videos")
            public boolean keepRendering = true;
        }

        @Spec(value = "multimedia", disableStatic = true)
        public static final class Multimedia {
            @Spec.Field(suffix = "blocks")
            @Comment("Max volume distance radius")
            @NumberConditions(minInt = 8, maxInt = 512)
            public int maxVolumeDistance = 64;

            @Spec.Field(suffix = "%")
            @Comment("Max volume value")
            @NumberConditions(minInt = 10, maxInt = 100)
            public int maxVolume = 100;

            @Spec.Field
            @Comment("Makes Minecraft master volume affects waterframes volume")
            public boolean masterVolume = false;

            @Spec.Field
            @Comment({
                    "Enables compatibility with VSEureka",
                    "In case VS breaks something on their side, this option should stop client/server crashing",
                    "Or if the audio isn't working, disable this option should help",
                    "(This option is called VSEureka because valkirienskies is too long, and VS may be misleading)"
            })
            public boolean vsEurekaCompat = true;

            @Spec.Field
            @Comment({
                    "Enables compatibility with Sable (used by Create: Simulated / Aeronautics contraptions)",
                    "Projects sub-level block positions to global space so audio attenuates correctly from contraption-mounted displays",
                    "Disable if sable misbehaves or audio stops working while using it"
            })
            public boolean sableCompat = true;
        }

        @Spec(value = "block_behavior", disableStatic = true)
        public static final class Behavior {
            @Spec.Field
            @Comment("Enable light feature on frames while is playing")
            public boolean lightOnPlay = true;

            @Spec.Field
            @Comment({"Forces light feature on frames while is playing", "Requires lightOnPlay be true"})
            public boolean forceLightOnPlay = false;

            @Spec.Field
            @Comment("Redstone interaction options")
            public final Redstone redstone = new Redstone();

            @Spec(value = "redstone", disableStatic = true)
            public static final class Redstone {
                @Spec.Field
                @Comment("Enable the feature")
                public boolean enable = true;

                @Spec.Field
                @Comment("Redstone inputs forces paused playback and ignores any other control sources")
                public boolean masterMode = false;
            }
        }

        @Spec(value = "remote_control", disableStatic = true)
        public static final class Remote {
            @Spec.Field(suffix = "blocks")
            @Comment("Distance in blocks of RC range")
            @NumberConditions(minInt = 4, maxInt = 256)
            public int distance = 32;
        }

        @Spec(value = "permissions", disableStatic = true)
        public static final class Permissions {
            @Spec.Field
            @Comment({
                    "Enables Permission API integration",
                    "NeoForge provides its own permissions API compatible with permissions mods like Luckperms or FTB Ranks",
                    "Fabric has none: there every node falls back to the vanilla operator level",
                    "This config enables integrations and ignores all below settings"
            })
            public boolean usePermissionsAPI = false;

            @Spec.Field
            @Comment("Changes if players in Adventure mode can use displays")
            public boolean usableInAdventureMode = false;

            @Spec.Field
            @Comment("Changes if players in Survival mode can use displays")
            public boolean usableInSurvivalMode = true;

            @Spec.Field
            @Comment("Changes if any player can use displays, otherwise only admins can use it")
            public boolean usableForAnyone = true;

            @Spec.Field
            @Comment("Allow saving for anyone without OP permissions")
            public boolean allowSaving = true;

            @Spec.Field
            @Comment("Allow interacting (open gui) for all remotes")
            public boolean usableRemote = true;

            @Spec.Field
            @Comment("Allow binding remotes on any display")
            public boolean usableRemoteBinding = true;

            @Spec.Field
            @Comment("Whitelist configuration: please stop bugging me with this :(")
            public final Whitelist whitelist = new Whitelist();

            @Spec(value = "whitelist", disableStatic = true)
            public static final class Whitelist {
                @Spec.Field
                @Comment({
                        "Enables whitelist feature",
                        "[WARNING]: THE AUTHOR OF THE MOD (SRRAPERO720) IS NOT RESPONSIBLE IF IN YOUR SERVER SOMEONE PUTS NSFW MEDIA",
                        "WATERMEDIA HAVE SUPPORT FOR ADULT PAGES AND WHITELIST WAS DESIGNED TO PREVENT THAT",
                        "MIMIMIMI THE KIDS, SHUT UP, I GIVE YOU THE OPTIONS ENABLED _BY DEFAULT_ TO PREVENT THAT"
                })
                public boolean enable = true;

                @Spec.Field
                @Comment("Moves the whitelist into the darkside")
                public boolean blacklistMode = false;

                @Spec.Field
                @Comment({
                        "Allowed hosts: domain names (their subdomains included), machine names like localhost and IP addresses",
                        "An entry that is not a bare host is dropped; links, ports and paths are not hosts"
                })
                @ListConditions(filter = Host.class)
                public List<String> urls = new ArrayList<>(List.of(WHITELIST));
            }
        }
    }

    /** Values of this machine only; a dedicated server never writes them. */
    @Spec(value = "waterframes-client", format = WaterConfig.FORMAT_TOML)
    public static final class Client {
        @Spec.Field
        @Comment("Configurations to override server config")
        public static final Overrides overrideConfig = new Overrides();

        @Spec.Field
        @Comment({
                "Routes display audio through Minecraft's sound engine",
                "Displays become regular game sounds: Jukebox/Note Blocks volume applies and other mods can detect and customize them (e.g. Sound Physics)",
                "Disable to drive the OpenAL source directly like older versions"
        })
        public static boolean soundEngineIntegration = true;

        private Client() {}

        @Spec(value = "overrideConfig", disableStatic = true)
        public static final class Overrides {
            @Spec.Field
            @Comment("Enables the option")
            public boolean enable = false;

            @Spec.Field
            @Comment({
                    "overrides 'rendering.keepRendering' of the server config",
                    "Enables media processing and rendering, disabling it will not render nothing, you can still hear videos"
            })
            public boolean keepRendering = false;

            @Spec.Field
            @Comment({"Enables compatibility with shaders", "This is not enabled by default because i am tired"})
            public boolean shaderMode = false;
        }
    }

    // THE CANONICAL HOSTS OF A CONFIG LIST, WITH THE LIST AND ITS HASH TO TELL WHEN IT IS OUT OF DATE
    private record Sites(List<String> source, int hash, String[] hosts) {}

    /** Whitelist entry filter: bare hosts only, the same rule {@link #addOnWhitelist} enforces. */
    public static final class Host implements Predicate<String> {
        @Override
        public boolean test(final String host) {
            return host(host) != null;
        }
    }

    // ==========================================================================
    // LIFECYCLE AND SYNC
    // ==========================================================================

    /** Loads the server file; both sides need it, a client keeps it for its own singleplayer worlds. */
    public static void init() {
        WaterConfig.init();
        serverSpec = register(Server.class);
    }

    /** Loads the client file; only the client entry calls it, so a dedicated server never writes one. */
    public static void initClient() {
        clientSpec = register(Client.class);
    }

    /** Hands the server values to one player. */
    public static void sync(final ServerPlayer player) {
        if (serverSpec != null) Platform.INSTANCE.toPlayer(player, new ConfigSyncPacket(values(serverSpec, new HashMap<>())));
    }

    /** Hands the server values to every player after they changed. */
    public static void sync(final MinecraftServer server) {
        if (serverSpec == null) return;
        final ConfigSyncPacket packet = new ConfigSyncPacket(values(serverSpec, new HashMap<>()));
        for (final ServerPlayer player: server.getPlayerList().getPlayers()) Platform.INSTANCE.toPlayer(player, packet);
    }

    /** Takes the values of the server this client plays on; the local ones are set aside until {@link #restore()}. */
    public static void remote(final Map<String, String> values) {
        // THE INTEGRATED SERVER SHARES THESE VERY FIELDS WITH THIS CLIENT: ITS VALUES ARE ALREADY IN FORCE
        if (serverSpec == null || Minecraft.getInstance().hasSingleplayerServer()) return;
        if (local == null) local = values(serverSpec, new HashMap<>());
        apply(serverSpec, values);
    }

    /** Gives this client its own server values back once it leaves a remote server. */
    public static void restore() {
        if (local == null) return;
        apply(serverSpec, local);
        local = null;
    }

    // ==========================================================================
    // GETTERS: RENDERING AND MULTIMEDIA
    // ==========================================================================

    public static float maxWidth() { return (float) Server.rendering.maxWidth; }
    public static float maxHeight() { return (float) Server.rendering.maxHeight; }
    // EVERY CLAMP ALSO REFUSES NaN, INFINITIES AND NEGATIVES: A FORGED VALUE MUST NEVER MAKE A DISPLAY VANISH
    public static float maxWidth(float width) { return Float.isFinite(width) ? Math.clamp(width, 0.1f, maxWidth()) : maxWidth(); }
    public static float maxHeight(float height) { return Float.isFinite(height) ? Math.clamp(height, 0.1f, maxHeight()) : maxHeight(); }

    public static int maxRenDis() { return Server.rendering.maxRenderDistance; }
    public static int maxRenDis(int value) { return Math.clamp(value, 0, maxRenDis()); }

    public static float maxProjDis() { return (float) Server.rendering.maxProjectionDistance; }
    public static float maxProjDis(float value) { return Float.isFinite(value) ? Math.clamp(value, 0f, maxProjDis()) : maxProjDis(); }

    public static boolean keepsRendering() { return Client.overrideConfig.enable ? Client.overrideConfig.keepRendering : Server.rendering.keepRendering; }
    public static boolean useLightOnPlay() { return Server.behavior.lightOnPlay; }
    public static boolean forceLightOnPlay() { return Server.behavior.forceLightOnPlay; }

    public static int maxVolDis() { return Server.multimedia.maxVolumeDistance; }
    public static int maxVolDis(int value) { return Math.clamp(value, 0, maxVolDis()); }
    public static boolean useMasterVolume() { return Server.multimedia.masterVolume; }
    public static boolean soundIntegration() { return Client.soundEngineIntegration; }
    public static boolean vsEurekaCompat() { return Server.multimedia.vsEurekaCompat; }
    public static boolean sableCompat() { return Server.multimedia.sableCompat; }

    public static int maxVol() { return Server.multimedia.maxVolume; }
    public static int maxVol(int value) { return Math.max(Math.min(value, maxVol()), 0); }

    // ==========================================================================
    // GETTERS: BEHAVIOR
    // ==========================================================================

    public static boolean useRedstone() { return Server.behavior.redstone.enable; }
    public static boolean useMasterModeRedstone() { return useRedstone() && Server.behavior.redstone.masterMode; }
    public static int maxRcDis() { return Server.remote.distance; }
    public static boolean shaderMode() { return Client.overrideConfig.shaderMode; }
    public static void shaderMode(boolean value) {
        Client.overrideConfig.shaderMode = value;
        if (clientSpec != null) clientSpec.setDirty(true);
    }

    // ==========================================================================
    // PERMISSIONS AND WHITELIST
    // ==========================================================================

    public static boolean useInAdv() { return Server.permissions.usableInAdventureMode; }
    public static boolean useInSurv() { return Server.permissions.usableInSurvivalMode; }
    public static boolean useForAnyone() { return Server.permissions.usableForAnyone; }
    public static boolean useWhitelist() { return Server.permissions.whitelist.enable; }

    /** Turns the whitelist on or off, saves it and pushes it to every player. */
    public static boolean useWhitelist(MinecraftServer server, boolean state) {
        Server.permissions.whitelist.enable = state;
        changed(server);
        return state;
    }

    public static boolean toggleWhitelist(MinecraftServer server) {
        return useWhitelist(server, !useWhitelist());
    }

    /** Adds a host to the whitelist in its canonical form; false when the text names no host, the same rule the config file enforces. */
    public static boolean addOnWhitelist(final MinecraftServer server, final String text) {
        final String host = host(text);
        if (host == null) return false;
        final List<String> urls = Server.permissions.whitelist.urls;
        for (final String entry: urls) if (host.equals(host(entry))) return true;
        Server.permissions.whitelist.urls = new ArrayList<>(urls);
        Server.permissions.whitelist.urls.add(host);
        changed(server);
        return true;
    }

    /** Removes a host from the whitelist, found by the host it names however the file wrote it. */
    public static boolean removeOnWhitelist(final MinecraftServer server, final String text) {
        final String host = host(text);
        final List<String> urls = new ArrayList<>(Server.permissions.whitelist.urls);
        if (host == null || !urls.removeIf(entry -> host.equals(host(entry)))) return false;
        Server.permissions.whitelist.urls = urls;
        changed(server);
        return true;
    }

    /** Whether the whitelist lets a link play, judged by the host the link was written with. */
    public static boolean isWhiteListed(final String url) {
        if (!useWhitelist()) return true;
        // ONLY A LINK TO A SITE HAS A HOST TO JUDGE, AND WATERMEDIA'S OWN SERVERS (THE water:// LINKS LEFT) ARE ALWAYS WELCOME
        if (!WaterFrames.isLink(url)) return false;
        if (url.regionMatches(true, 0, "water://", 0, 8)) return true;

        final String host;
        try {
            final URI uri = new URI(url);
            String authority = uri.getHost();
            // JAVA SPLITS NO AUTHORITY IT DISLIKES (UNDERSCORES, UNICODE): THE USER ENDS AT THE LAST @ AND ONLY A NUMERIC
            // PORT IS CUT OFF, ANYTHING ELSE AFTER A COLON LEAVES A TEXT THAT IS NO HOST
            if (authority == null && uri.getRawAuthority() != null) {
                authority = AUTHORITY_PORT.matcher(uri.getRawAuthority().substring(uri.getRawAuthority().lastIndexOf('@') + 1)).replaceFirst("");
            }
            host = host(authority);
        } catch (final URISyntaxException e) {
            return false;
        }
        // A LINK WHOSE HOST CANNOT BE READ IS REFUSED IN BOTH MODES: A BLACKLIST MUST NOT BE DODGED WITH A STRANGE SPELLING
        if (host == null) return false;

        // THE LIST IS READ IN CANONICAL FORM, BUILT AGAIN ONLY WHEN IT CHANGED: A PLAYLIST PACKET ASKS HERE ONCE PER LINE
        final List<String> urls = Server.permissions.whitelist.urls;
        Sites known = sites;
        if (known == null || known.source != urls || known.hash != urls.hashCode()) {
            final List<String> hosts = new ArrayList<>(urls.size());
            for (final String entry: urls) {
                final String site = host(entry);
                if (site != null) hosts.add(site);
            }
            sites = known = new Sites(urls, urls.hashCode(), hosts.toArray(String[]::new));
        }

        final boolean blacklist = Server.permissions.whitelist.blacklistMode;
        // A SITE COVERS ITS SUBDOMAINS AT A DOT BOUNDARY; AN ADDRESS ONLY MATCHES ITSELF, NO VALID HOST ENDS WITH ONE
        for (final String site: known.hosts) if (host.equals(site) || host.endsWith('.' + site)) return !blacklist;
        return blacklist;
    }

    /**
     * Whether a player may use a display from where they stand: the display's own permission, or a
     * remote bound to it in hand, and either way within remote range. Every command and data packet
     * from a client goes through here before it touches the block.
     */
    public static boolean canControl(final ServerPlayer player, final DisplayTile tile) {
        // REMOTE RANGE OR ARM REACH, WHICHEVER IS LONGER: A SHORT REMOTE RANGE MUST NOT REFUSE A HAND ON THE BLOCK
        final double reach = Math.max(maxRcDis(), player.blockInteractionRange() + 3);
        if (tile.getLevel() != player.level() || WaterFrames.getDistance(tile, player.position()) >= reach) return false;
        if (canInteractBlock(player, tile.getDisplayBlock())) return true;
        final BlockPos pos = tile.getBlockPos();
        return canInteractRemote(player) && (RemoteControl.bound(player.getMainHandItem(), player.level(), pos) || RemoteControl.bound(player.getOffhandItem(), player.level(), pos));
    }

    /** Returns whether a player may put this media on a display; an empty text clears it. */
    public static boolean canSave(final Player player, final String url) {
        // A LINK IS JUDGED BY ITS HOST. ANYTHING ELSE IS A PATH ON SOMEBODY'S DISK: IT NAMES NO HOST AND IS NEVER LOOKED UP
        // HERE (A SHARE PATH WOULD MAKE THIS MACHINE CALL ITS SERVER), SO ONLY THOSE WHO BYPASS THE WHITELIST SET ONE
        final boolean link = WaterFrames.isLink(url);
        if (Server.permissions.usePermissionsAPI) {
            // THE PERMISSION HANDLER ONLY EXISTS ON THE SERVER; A CLIENT ASKING IS OPTIMISTIC AND THE SERVER DECIDES
            if (!(player instanceof final ServerPlayer server)) return true;
            if (!Platform.INSTANCE.permission(server, Permission.DISPLAYS_EDIT)) return false;
            // CLEARING A DISPLAY NEEDS NO WHITELIST, THERE IS NO HOST TO JUDGE
            return url.isEmpty() || link && isWhiteListed(url) || Platform.INSTANCE.permission(server, Permission.WHITELIST_BYPASS);
        }
        if (isAdmin(player) || url.isEmpty()) return true;
        return link && Server.permissions.allowSaving && isWhiteListed(url);
    }

    public static boolean canInteractBlock(Player player, DisplayBlock block) {
        if (Server.permissions.usePermissionsAPI) {
            if (!(player instanceof final ServerPlayer server)) return true;
            return Platform.INSTANCE.permission(server, Permission.DISPLAYS_INTERACT) || Platform.INSTANCE.permission(server, block.caps.permission());
        } else {
            GameType gameType = (player instanceof final ServerPlayer serverPlayer)
                    ? serverPlayer.gameMode.getGameModeForPlayer()
                    : Minecraft.getInstance().gameMode.getPlayerMode();

            if (isAdmin(player)) return true;
            if (!useInSurv() && gameType.equals(GameType.SURVIVAL)) return false;
            if (!useInAdv() && gameType.equals(GameType.ADVENTURE)) return false;
        }

        return useForAnyone();
    }

    public static boolean canInteractRemote(Player player) {
        if (Server.permissions.usePermissionsAPI) {
            if (!(player instanceof final ServerPlayer server)) return true;
            return Platform.INSTANCE.permission(server, Permission.REMOTE_INTERACT) || isOwner(player);
        } else {
            if (isAdmin(player)) return true;
            return Server.permissions.usableRemote;
        }
    }

    public static boolean canBindRemote(Player player) {
        if (Server.permissions.usePermissionsAPI) {
            if (!(player instanceof final ServerPlayer server)) return true;
            return Platform.INSTANCE.permission(server, Permission.REMOTE_BIND) || isOwner(player);
        } else {
            if (isAdmin(player)) return true;
            return Server.permissions.usableRemoteBinding;
        }
    }

    /** Operators and the owner of a singleplayer world, judged the same way on both sides so the screen never promises what the server refuses. */
    public static boolean isAdmin(Player player) {
        if (isOwner(player)) return true;
        if (player instanceof final ServerPlayer server) return server.hasPermissions(4) || server.server.isSingleplayerOwner(server.getGameProfile());
        IntegratedServer integrated = Minecraft.getInstance().getSingleplayerServer();
        return integrated != null ? integrated.isSingleplayerOwner(player.getGameProfile()) : player.hasPermissions(4);
    }

    public static boolean isOwner(Player player) {
        // OWNER
        String name = player.getGameProfile().getName();
        return name.equals("SrRaapero720") || name.equals("SrRapero720");
    }

    // ==========================================================================
    // UTILITY
    // ==========================================================================

    // CANONICAL FORM OF A HOST, THE ONE THE WHITELIST COMPARES: LOWERCASE ASCII WITHOUT BRACKETS OR TRAILING DOT, AN
    // IPV6 WRITTEN IN FULL. NULL WHEN THE TEXT NAMES NO HOST. NOTHING HERE ASKS THE DNS
    private static String host(final String text) {
        if (text == null) return null;
        String host = text.trim().toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
        if (host.indexOf(':') != -1) {
            if (!HOST_IPV6.matcher(host).matches()) return null;
            // A BRACKETED TEXT IS ONLY EVER PARSED AS A LITERAL; A MAPPED IPV4 COMES BACK AS THE IPV4 IT IS
            try {
                return InetAddress.getByName('[' + host + ']').getHostAddress();
            } catch (final UnknownHostException e) {
                return null;
            }
        }
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (HOST_IPV4.matcher(host).matches()) return host;
        try {
            host = IDN.toASCII(host).toLowerCase(Locale.ROOT);
        } catch (final IllegalArgumentException e) {
            return null;
        }
        return HOST_NAME.matcher(host).matches() && !HOST_DISGUISED.matcher(host).matches() ? host : null;
    }

    // A FILE THAT FAILS TO LOAD LEAVES THE DEFAULTS IN FORCE; THE MOD STILL RUNS ON THEM. WATERCONFIG ONLY WRITES A
    // FILE IT CREATED OR SAW CHANGE, SO THE SPEC IS MARKED: A FILE FROM AN OLDER LAYOUT GETS THE CURRENT KEYS
    private static ConfigSpec register(final Class<?> spec) {
        try {
            final ConfigSpec loaded = WaterConfig.registerBlocking(spec);
            loaded.setDirty(true);
            return loaded;
        } catch (final RuntimeException e) {
            LOGGER.error(IT, "Failed to load the {} config, running on defaults", spec.getSimpleName(), e);
            return null;
        }
    }

    // A SERVER-SIDE CHANGE REACHES THE FILE ON THE NEXT WATERCONFIG PASS AND EVERY CLIENT RIGHT AWAY
    private static void changed(final MinecraftServer server) {
        if (serverSpec != null) serverSpec.setDirty(true);
        sync(server);
    }

    // FLATTENS A SPEC INTO id -> TEXT; THE SERVER SPEC ONLY HOLDS BOOLEANS, NUMBERS AND HOST LISTS
    @SuppressWarnings("unchecked")
    private static Map<String, String> values(final ConfigGroup group, final Map<String, String> out) {
        for (final IConfigField<?, ?> field: group.getFields()) {
            if (field instanceof final ConfigGroup child) values(child, out);
            else out.put(field.id(), field.get() instanceof final List<?> list ? String.join(SEPARATOR, (List<String>) list) : String.valueOf(field.get()));
        }
        return out;
    }

    // THE INVERSE OF values(); A KEY THE OTHER SIDE DOES NOT KNOW KEEPS ITS VALUE, AND EVERY WRITE IS VALIDATED
    // AGAINST THE SPEC, SO A HOSTILE SERVER CANNOT PUSH A VALUE BEYOND THE LIMITS THIS CLIENT ACCEPTS
    private static void apply(final ConfigGroup group, final Map<String, String> values) {
        for (final IConfigField<?, ?> field: group.getFields()) {
            if (field instanceof final ConfigGroup child) {
                apply(child, values);
                continue;
            }
            final String value = values.get(field.id());
            if (value == null) continue;
            final Class<?> type = field.type();
            field.set0(type == Boolean.class ? Boolean.valueOf(value)
                    : type == Integer.class ? Integer.valueOf(value)
                    : type == Double.class ? Double.valueOf(value)
                    : type == List.class ? new ArrayList<>(value.isEmpty() ? List.of() : List.of(value.split(SEPARATOR)))
                    : value);
        }
    }
}
