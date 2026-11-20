package me.srrapero720.waterframes.client.ui.screen.widget;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterframes.WaterFramesConfig;
import me.srrapero720.waterui.theme.Drawable;
import me.srrapero720.waterui.widget.InputText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.watermedia.api.player.MRL;
import org.watermedia.api.player.PlayerAPI;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** URL entry that colours its border by validity and explains why it is rejected. */
public class UrlField extends InputText {
    // TICKS THE TEXT MUST REST BEFORE THE MEDIA API HEARS OF IT: EVERY ASK IS A FETCH JOB THAT CALLS THE SITE,
    // AND A LINK TYPED BY HAND WOULD FIRE ONE PER KEYSTROKE
    private static final int SETTLE_TICKS = 10;
    // CHARACTERS A TEXT MUST GAIN OR LOSE IN ONE TICK TO COUNT AS A PASTE; A FAST HAND LANDS TWO OR THREE, NEVER THIS MANY
    private static final int PASTE_SIZE = 8;

    // THE TEXT BEING JUDGED, HOW LONG IT RESTED AND THE MEDIA THE API ANSWERED FOR IT, ASKED ONCE PER TEXT
    private String watched;
    private int rested;
    private boolean asked;
    private MRL media;

    // EMPTY ON PURPOSE: THIS FIELD ADDS A SOURCE, IT IS NOT A VIEW OF WHAT IS PLAYING
    public UrlField() {
        super("url");
        // OWN FRAME WIDTH: THE ACCENT BORDER MUST SHOW EVEN ON THEMES WHOSE ROLE HAS NO BORDER
        this.border(1);
    }

    public String url() {
        final String text = this.text();
        return text == null || text.isBlank() ? null : text.trim();
    }

    /** Returns whether the rested text is media the api can open; false while it is still being typed. */
    public boolean valid() {
        if (this.media == null) return false;
        final MRL.Status status = this.media.status();
        return status == MRL.Status.FETCHING || status.loaded();
    }

    /** Judges the text at once, for a submit that must not wait out the typing rest. */
    public boolean settle() {
        final String url = this.url();
        if (!this.asked || !Objects.equals(url, this.watched)) {
            this.watched = url;
            this.rested = SETTLE_TICKS;
            this.ask();
        }
        return this.valid();
    }

    @Override
    public void tick() {
        super.tick();
        final String url = this.url();
        if (!Objects.equals(url, this.watched)) {
            // A PASTE LANDS WHOLE AND IS JUDGED AT ONCE; TYPING MOVES A FEW CHARACTERS AT MOST AND WAITS FOR THE REST
            final int moved = Math.abs((url == null ? 0 : url.length()) - (this.watched == null ? 0 : this.watched.length()));
            this.watched = url;
            this.rested = moved >= PASTE_SIZE ? SETTLE_TICKS : 0;
            this.asked = false;
            this.media = null;
        } else if (this.rested < SETTLE_TICKS) this.rested++;
        if (this.rested >= SETTLE_TICKS && !this.asked) this.ask();
    }

    // ASKS THE API FOR THE MEDIA BEHIND THE WATCHED TEXT, ONCE PER TEXT: THE ASK IS A FETCH JOB AND, FOR A PATH, A
    // LOOK AT THE DISK. SEARCH TERMS AND HALF A SCHEME NEVER REACH THE API
    private void ask() {
        this.asked = true;
        this.media = null;
        final String url = this.watched;
        if (url == null) return;
        try {
            // A LINK NAMES WHERE IT LEADS: A SCHEME AND AN AUTHORITY (file: HAS NONE BY NATURE)
            final URI uri = new URI(url);
            if (uri.isAbsolute() && (uri.getRawAuthority() != null || "file".equalsIgnoreCase(uri.getScheme()))) {
                this.media = PlayerAPI.mrl(uri);
                return;
            }
        } catch (final URISyntaxException e) {
            // NO LINK, IT MAY STILL BE A PATH
        }
        // A PATH TYPED AT THIS VERY MACHINE, SO ITS DISK IS THE ONE TO ASK. A SHARE IS NEVER LOOKED UP, THE GAME WOULD
        // WAIT FOR ITS SERVER: IT IS WRITTEN AS A file://server/share LINK INSTEAD
        if (url.startsWith("\\\\") || url.startsWith("//")) return;
        try {
            if (Files.isRegularFile(Path.of(url))) this.media = PlayerAPI.mrl(url);
        } catch (final InvalidPathException e) {
            // NO PATH EITHER
        }
    }

    // STATIC FRAME: WHETHER THE TEXT IS USABLE IS THE BUTTON'S JOB TO SAY, NOT THE FIELD'S
    @Override
    protected Drawable borderDisplay() {
        return theme().accentBorder();
    }

    @Override
    protected Drawable faceDisplay() {
        return theme().field();
    }

    @Override
    public List<Component> tooltip() {
        if (this.url() == null) {
            return List.of(Component.literal(ChatFormatting.BLUE + translate("waterframes.gui.url.tooltip.empty")));
        }
        // THE SITE LISTS AND THE MATURE CONTENT SWITCH OF WATERMEDIA REFUSE A MEDIA BEFORE ANY PERMISSION IS ASKED
        if (this.media != null && this.media.status() == MRL.Status.BLOCKED) {
            return List.of(Component.literal(ChatFormatting.RED + translate(SourceRow.blocked(this.media))));
        }
        if (this.valid() && !WaterFramesConfig.canSave(Minecraft.getInstance().player, this.url())) {
            final String key = WaterFrames.isLink(this.url()) ? "waterframes.gui.url.tooltip.no_permission" : "waterframes.gui.url.tooltip.local_path";
            return List.of(Component.literal(ChatFormatting.RED + translate(key)));
        }
        // NOTHING OF ITS OWN: FALL BACK TO THE GENERIC tooltip= SUPPLIER INSTEAD OF DROPPING IT (M10)
        return super.tooltip();
    }
}
