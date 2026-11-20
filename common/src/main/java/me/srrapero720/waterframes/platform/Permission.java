package me.srrapero720.waterframes.platform;

/** Permission nodes of the mod, with the answer a permission API gives when nothing else decides. */
public enum Permission {
    DISPLAYS_EDIT("waterframes.displays.save", false, "Save changes on displays", "Allows saving links on displays"),
    DISPLAYS_INTERACT("waterframes.displays.interact", true, "Interact with displays", "Allows interact (open) the Gui of all displays"),
    DISPLAYS_INTERACT_FRAME("waterframes.displays.interact.frame", true, "Interact with frame display", "Allows interact (open) the Gui of frame display"),
    DISPLAYS_INTERACT_PROJECTOR("waterframes.displays.interact.projector", true, "Interact with projector display", "Allows interact (open) the Gui of projector display"),
    DISPLAYS_INTERACT_TV("waterframes.displays.interact.tv", true, "Interact with tv display", "Allows interact (open) the Gui of tv display"),
    REMOTE_INTERACT("waterframes.remote.interact", true, "Interact with remotes", "Allows interact (open) the Gui of remotes"),
    REMOTE_BIND("waterframes.remote.bind", true, "Bind remotes to displays", "Allows bind displays on remotes"),
    WHITELIST_BYPASS("waterframes.whitelist.bypass", false, "Save any media on displays", "Allows saving local files and any other kind of link");

    public final String node;
    public final boolean granted;
    public final String title;
    public final String description;

    Permission(final String node, final boolean granted, final String title, final String description) {
        this.node = node;
        this.granted = granted;
        this.title = title;
        this.description = description;
    }
}
