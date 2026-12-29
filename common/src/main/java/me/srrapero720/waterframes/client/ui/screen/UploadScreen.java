package me.srrapero720.waterframes.client.ui.screen;

import me.srrapero720.waterframes.WaterFrames;
import me.srrapero720.waterui.screen.Dialog;
import me.srrapero720.waterui.format.UIVar;
import me.srrapero720.waterui.theme.Palette;
import me.srrapero720.waterui.widget.Button;
import me.srrapero720.waterui.widget.InputText;
import me.srrapero720.waterui.widget.ProgressBar;
import me.srrapero720.waterui.widget.Text;
import net.minecraft.network.chat.Component;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.watermedia.api.network.NetworkAPI;
import org.watermedia.api.network.PeerUpload;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import static me.srrapero720.waterframes.WaterFrames.LOGGER;

/**
 * Sends a local file to the WaterMedia file server and hands back the url it answers with. The server is
 * asked first and uploads stay off while it is silent. The picker is native and blocking, so it runs on its
 * own thread, and a running upload cannot be dismissed.
 */
public class UploadScreen extends Dialog {
    private static final int WIDTH = 212;
    private static final int HEIGHT = 102;
    // TICKS THE FILE SERVER GETS TO ANSWER BEFORE THE PANEL CALLS IT UNREACHABLE
    private static final int PROBE_TICKS = 40;
    private static final String[] FILTERS = { "*.mp4", "*.mkv", "*.webm", "*.mov", "*.mp3", "*.ogg", "*.wav", "*.png", "*.jpg", "*.jpeg", "*.gif" };

    private final Consumer<String> onUploaded;
    private final boolean peer;

    // RESOLVED FROM dialogs/upload.ui ON EVERY init(); THE FORMAT OWNS THE CHROME, JAVA ONLY WIRES BEHAVIOUR
    private Text title;
    private Text error;
    private Text notice;
    private Button confirm;
    private InputText path;
    // TRUE ONLY AFTER init() RESOLVED EVERY WIDGET, SO A BROKEN DOCUMENT NEVER NPEs A LATER PATH (H4)
    private boolean wired;

    // WRITTEN BY THE PICKER THREAD, READ ON THE TICK
    private volatile String chosen;
    private volatile boolean browsing;

    private NetworkAPI.UploadStatus status;
    private String uploaded;
    private boolean failed;
    // WHETHER THE FILE SERVER ANSWERED AND THE TICKS SPENT WAITING FOR IT
    private boolean online;
    private int probed;

    public UploadScreen(Consumer<String> onUploaded) {
        this(onUploaded, false);
    }

    public UploadScreen(Consumer<String> onUploaded, boolean peer) {
        super(WaterFrames.asResource("dialogs/upload"), WIDTH, HEIGHT);
        this.peer = peer;
        this.online = available();
        this.onUploaded = onUploaded;
        // ONE-LINE GATES REGISTER FOR THE INSTANCE'S LIFE (§5.6); THE STATEFUL confirm_enabled AND THE
        // HOT progress_value KEEP THEIR ANNOTATED METHODS
        this.registerVar("path_visible", () -> this.status == null);
        this.registerVar("progress_visible", () -> this.status != null && !this.failed);
        this.registerVar("browse_enabled", () -> !this.browsing && this.status == null);
        this.registerVar("entry_visible", () -> !this.failed);
        this.registerVar("error_visible", () -> this.failed);
        this.registerVar("notice_visible", () -> this.status == null && !this.online);
        this.registerUIEvent("confirm", () -> { if (wired) this.confirm(); });
    }

    // ---- LIVE BINDINGS (resolved by var name from dialogs/upload.ui, §5) -----------------

    @UIVar("confirm_enabled")
    public boolean confirmEnabled() {
        if (failed) return true;
        if (status == null) return online && path != null && !path.text().isBlank();
        return status.failed() || status.completed();
    }

    @UIVar("progress_value")
    public long progressValue() {
        return status == null ? 0 : (long) status.percentage();
    }

    @Override
    public void init() {
        this.wired = false;

        this.title = (Text) this.get(WaterFrames.asResource("upload/title"));
        this.error = (Text) this.get(WaterFrames.asResource("upload/error"));
        this.notice = (Text) this.get(WaterFrames.asResource("upload/notice"));
        this.confirm = (Button) this.get(WaterFrames.asResource("upload/confirm"));
        this.path = (InputText) this.get(WaterFrames.asResource("upload/path"));
        Button browse = (Button) this.get(WaterFrames.asResource("upload/browse"));
        ProgressBar progress = (ProgressBar) this.get(WaterFrames.asResource("upload/progress"));
        // A BROKEN dialogs/upload.ui LEAVES A LOOKUP NULL; NAME THE FIRST MISSING id AND SKIP THE WIRING (S7)
        final String missing = this.title == null ? "upload/title" : this.error == null ? "upload/error" : this.notice == null ? "upload/notice" : this.confirm == null ? "upload/confirm" : this.path == null ? "upload/path"
                : progress == null ? "upload/progress" : browse == null ? "upload/browse" : null;
        if (missing != null) {
            LOGGER.error("upload screen missing id '{}', skipping wiring", missing);
            return;
        }
        this.wired = true;
        if (peer) {
            this.title.text(translatable("waterframes.gui.peer.title"));
            this.confirm.text(translatable("waterframes.gui.peer.share"));
        }
        this.showNotice();

        // init() RE-RUNS ON RESIZE: THE REBUILT CHROME MUST REGAIN THE STATE ITS UPLOAD LIFECYCLE IMPLIES
        if (failed) {
            this.showFailure();
        } else if (uploaded != null) {
            this.confirm.text(Component.translatable("waterframes.gui.upload.add"));
        }
    }

    // BROWSE BUTTON HANDLER (onClick=browse): NATIVE DIALOGS BLOCK THEIR CALLER, SO NEVER THE RENDER THREAD
    public void browse(String id) {
        if (!wired || browsing || status != null) return;
        this.browsing = true;
        Thread thread = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(FILTERS.length);
                for (String filter: FILTERS) filters.put(stack.UTF8(filter));
                filters.flip();

                this.chosen = TinyFileDialogs.tinyfd_openFileDialog(
                        translate("waterframes.gui.upload.title"), null, filters,
                        translate("waterframes.gui.upload.filter"), false);
            } catch (Exception ignored) {
                // NO NATIVE DIALOG HERE; THE PATH CAN STILL BE TYPED OR DROPPED IN
            } finally {
                this.browsing = false;
            }
        }, "waterframes-file-chooser");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void filesDropped(List<Path> files) {
        if (!wired || status != null || files.isEmpty()) return;
        this.path.text(files.get(0).toString());
    }

    // CONFIRM BUTTON (onClick=confirm, REGISTERED IN init): IT UPLOADS FIRST AND ADDS THE FINISHED URL AFTER
    private void confirm() {
        if (failed) {
            this.close();
            return;
        }
        if (uploaded != null) {
            this.onUploaded.accept(uploaded);
            this.close();
            return;
        }
        if (status != null) return;

        File file = new File(path.text().trim());
        if (!file.isFile()) return;
        this.status = peer ? PeerUpload.upload(file) : NetworkAPI.upload(file);
        this.dirty();
    }

    // THE REASON GOES TO ITS OWN WRAPPED TEXT (AND WHOLE TO ITS TOOLTIP): A ONE-LINE FIELD CUT IT AFTER A FEW WORDS
    private void showFailure() {
        final Component reason = Component.literal(this.status != null && this.status.error() != null ? this.status.error() : "");
        this.title.text(translatable(peer ? "waterframes.gui.peer.failed" : "waterframes.gui.upload.failed"));
        this.title.color(Palette.RED_BORDER);
        this.error.text(reason);
        this.error.tooltip(List.of(reason));
        this.confirm.text(Component.translatable("waterframes.gui.upload.accept"));
    }

    // THE SERVER IS STILL BEING ASKED, OR IT STAYED SILENT AND THE TOOLTIP TELLS HOW TO REACH ONE
    private void showNotice() {
        if (peer) {
            this.notice.text(translatable("waterframes.gui.peer.offline"));
            this.notice.color(Palette.RED_BORDER);
            return;
        }
        final boolean waiting = this.probed < PROBE_TICKS;
        this.notice.text(translatable(waiting ? "waterframes.gui.upload.probing" : "waterframes.gui.upload.offline"));
        this.notice.color(waiting ? Palette.TEXT : Palette.RED_BORDER);
        if (waiting) return;
        Component where;
        try { where = translatable("waterframes.gui.upload.offline.where", NetworkAPI.remoteUrl()); }
        catch (final IllegalStateException e) { where = Component.literal(e.getMessage()); }
        this.notice.tooltip(List.of(where, translatable("waterframes.gui.upload.offline.owner"), translatable("waterframes.gui.upload.offline.config")));
    }

    private boolean available() {
        return peer ? PeerUpload.available() : NetworkAPI.serverEnabled();
    }

    /** An upload in flight has nowhere to go back to, so the panel stays put until it lands. */
    @UIVar("closeable")
    @Override
    public boolean closeable() {
        return status == null || status.completed() || status.failed();
    }

    @Override
    public void tick() {
        super.tick();
        if (!wired) return;
        String picked = this.chosen;
        if (picked != null) {
            this.path.text(picked);
            this.chosen = null;
        }

        if (status == null) {
            if (this.online) return;
            // THE API PACES ITS OWN REQUESTS AND KEEPS A TRUE ANSWER, SO IT IS ASKED ON EVERY TICK
            this.online = available();
            if (!this.online && this.probed < PROBE_TICKS && ++this.probed == PROBE_TICKS) this.showNotice();
            return;
        }

        // A FAILED UPLOAD: SAY SO ONCE AND LET THE SAME BUTTON DISMISS THE PANEL
        if (status.failed()) {
            if (failed) return;
            this.failed = true;
            this.showFailure();
            this.dirty();
            return;
        }

        if (!status.completed()) return;

        if (uploaded == null) {
            this.uploaded = status.uri().toString();
            this.confirm.text(Component.translatable("waterframes.gui.upload.add"));
        }
    }
}
