package com.sonic.dialer2.data

/**
 * Target tools exposed inside the CapCut-inspired Customise Centre workspace.
 */
enum class EditorToolTarget(val label: String) {
    LAYOUT("Layout"),
    BACKGROUND("Background"),
    COLOUR("Colour"),
    FONT("Font"),
    PHOTO("Photo"),
    ICONS("Icons"),
    LAYERS("Layers"),
    ANIMATE("Animate"),
    KEYFRAMES("Keyframes"),
    EFFECTS("Effects"),
    THEMES("Themes"),
    SOUND("Sound"),
    SIM("SIM & Role"),
    GAMING("Gaming"),
    ISLAND("Island"),
    DEMO("Demo Call"),
    MARKET("Catalogue"),
    PROJECT("Project & APK"),
    PERFORMANCE("Performance"),
    SYSTEM("System")
}

data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val target: EditorToolTarget,
    val keywords: List<String>,
    val screenType: ScreenType? = null,
    val backgroundSlot: String? = null
)

/**
 * Real searchable index powering the Customise Centre Settings Search modal.
 * Every entry navigates directly to the live tool, screen, or background slot.
 */
object SettingsSearchIndex {

    val entries: List<SettingsSearchEntry> = listOf(
        // Per-screen Backgrounds
        SettingsSearchEntry("bg_main", "Main App Background", "Global wallpaper behind tabs", EditorToolTarget.BACKGROUND, listOf("background", "wallpaper", "main", "global"), backgroundSlot = "MAIN"),
        SettingsSearchEntry("bg_dialpad", "Dialpad Background", "Wallpaper behind number pad", EditorToolTarget.BACKGROUND, listOf("background", "dialpad", "keypad", "wallpaper"), ScreenType.DIALPAD, "DIALPAD"),
        SettingsSearchEntry("bg_recents", "Recent Calls Background", "Wallpaper behind call history list", EditorToolTarget.BACKGROUND, listOf("background", "recents", "history", "calls"), ScreenType.DIALPAD, "RECENTS"),
        SettingsSearchEntry("bg_contacts", "Contacts Background", "Wallpaper behind address book", EditorToolTarget.BACKGROUND, listOf("background", "contacts", "address"), backgroundSlot = "CONTACTS"),
        SettingsSearchEntry("bg_contact_detail", "Contact Details Background", "Saved style slot for contact sheet", EditorToolTarget.BACKGROUND, listOf("background", "contact", "details", "sheet"), backgroundSlot = "CONTACT_DETAILS"),
        SettingsSearchEntry("bg_incoming", "Incoming Call Background", "Full-screen ringing wallpaper", EditorToolTarget.BACKGROUND, listOf("background", "incoming", "ringing", "caller"), ScreenType.INCOMING, "INCOMING"),
        SettingsSearchEntry("bg_outgoing", "Outgoing Call Background", "Dialling screen wallpaper", EditorToolTarget.BACKGROUND, listOf("background", "outgoing", "dialling"), ScreenType.OUTGOING, "OUTGOING"),
        SettingsSearchEntry("bg_ongoing", "Ongoing Call Background", "Active in-call wallpaper", EditorToolTarget.BACKGROUND, listOf("background", "ongoing", "active"), ScreenType.ONGOING, "ONGOING"),
        SettingsSearchEntry("bg_editor", "Customise Centre Background", "Editor workspace backdrop", EditorToolTarget.BACKGROUND, listOf("background", "editor", "studio", "customise"), backgroundSlot = "CUSTOMISE_CENTRE"),

        // Layout & Canvas
        SettingsSearchEntry("layout_pos", "Position, Size & Margin", "Drag, pinch-zoom, resize, rotate", EditorToolTarget.LAYOUT, listOf("layout", "position", "size", "width", "height", "margin", "padding", "rotate", "corner", "grid", "snap")),
        SettingsSearchEntry("layout_dialpad", "Edit Dialpad Canvas", "Customize keypad buttons and display", EditorToolTarget.LAYOUT, listOf("dialpad", "keypad", "buttons", "call button"), ScreenType.DIALPAD),
        SettingsSearchEntry("layout_incoming", "Edit Incoming Call Canvas", "Caller photo, name, answer & decline", EditorToolTarget.LAYOUT, listOf("incoming", "accept", "decline", "photo", "caller"), ScreenType.INCOMING),
        SettingsSearchEntry("layout_ongoing", "Edit Ongoing Call Canvas", "Mute, speaker, hold, bluetooth, end", EditorToolTarget.LAYOUT, listOf("ongoing", "mute", "speaker", "hold", "bluetooth"), ScreenType.ONGOING),

        // Colour, Font, Photo, Icons, Layers
        SettingsSearchEntry("colour_studio", "Colour Studio & Palette", "Accent, surface, glass opacity, gradients", EditorToolTarget.COLOUR, listOf("colour", "color", "palette", "accent", "hex", "gradient", "dark", "light", "theme")),
        SettingsSearchEntry("font_studio", "Font Studio & Typography", "Family, weight, spacing, outline, text background", EditorToolTarget.FONT, listOf("font", "typography", "text", "weight", "italic", "stroke", "outline", "shadow", "letter spacing")),
        SettingsSearchEntry("photo_studio", "Photo & Image Studio", "Element image, brightness, contrast, blur, flip", EditorToolTarget.PHOTO, listOf("photo", "image", "crop", "blur", "brightness", "contrast", "saturation", "sepia", "grayscale", "flip")),
        SettingsSearchEntry("icon_studio", "Icon & Shape Studio", "Circle, pill, rounded, square, custom icons", EditorToolTarget.ICONS, listOf("icon", "shape", "circle", "pill", "rounded", "square", "border")),
        SettingsSearchEntry("layer_mgr", "Layer Manager", "Visibility, lock, z-order, duplicate, group", EditorToolTarget.LAYERS, listOf("layer", "layers", "z-index", "lock", "hide", "show", "duplicate", "delete", "group", "order")),

        // Animation, Keyframes, Effects
        SettingsSearchEntry("anim_lib", "Animation Studio (47 Presets)", "In / Out / Loop presets, easing, bezier", EditorToolTarget.ANIMATE, listOf("animation", "animate", "preset", "spring", "bounce", "slide", "fade", "glitch", "neon", "shatter", "bezier", "easing")),
        SettingsSearchEntry("kf_editor", "Keyframe Timeline Editor", "Add/delete diamond keyframes, scrub, preview", EditorToolTarget.KEYFRAMES, listOf("keyframe", "timeline", "diamond", "scrub", "play", "pause", "loop")),
        SettingsSearchEntry("fx_status", "Effects & Media Support Status", "Real Compose FX vs unimplemented video engine FX", EditorToolTarget.EFFECTS, listOf("effects", "video", "chroma", "ai", "tracking", "captions", "stabilisation", "blur", "glitch", "mask")),

        // Themes, Sound, SIM, Gaming, Project, Performance, System
        SettingsSearchEntry("themes_pkg", "Themes Import & Export", "Save, apply, import/export .json theme packs", EditorToolTarget.THEMES, listOf("theme", "themes", "preset", "export", "import", "backup", "json", "save")),
        SettingsSearchEntry("sound_haptic", "Sound & Haptic Studio", "Keypad tones, vibration patterns, intensity", EditorToolTarget.SOUND, listOf("sound", "haptic", "vibrate", "vibration", "tone", "dtmf", "ringtone")),
        SettingsSearchEntry("sim_role", "Default Dialer & SIM Settings", "Request dialer role, dual-SIM policy, incoming mode", EditorToolTarget.SIM, listOf("sim", "dual", "default", "dialer", "role", "telecom", "carrier", "ask every time")),
        SettingsSearchEntry("gaming_mode", "Gaming Mode Call Controls", "Per-app rules, heads-up only, keep game foreground", EditorToolTarget.GAMING, listOf("gaming", "game", "heads-up", "banner", "interrupt", "usage access", "silent", "speaker", "mute")),
        SettingsSearchEntry("island_editor", "Dynamic Island Live Editor", "Width, height, corner, material, border, overlay", EditorToolTarget.ISLAND, listOf("dynamic island", "island", "pill", "notch", "overlay", "floating", "waveform")),
        SettingsSearchEntry("demo_call", "Demo Call Simulator", "Simulate incoming/outgoing/ongoing without real calls", EditorToolTarget.DEMO, listOf("demo", "simulator", "preview", "test call", "fake call")),
        SettingsSearchEntry("local_market", "Offline Theme & Island Catalogue", "Apply lightweight local themes and Island presets", EditorToolTarget.MARKET, listOf("marketplace", "catalogue", "packs", "amoled", "aurora", "download")),
        SettingsSearchEntry("project_apk", "Project ZIP & APK Update Manager", "Browse SAF project ZIP, verify APK signer SHA-256", EditorToolTarget.PROJECT, listOf("project", "zip", "apk", "update", "install", "signature", "sha-256", "version", "file")),
        SettingsSearchEntry("perf_profile", "Performance & Low-RAM Profile", "Balanced, Standard, Low RAM (4 GB), Gaming, Reduced Motion", EditorToolTarget.PERFORMANCE, listOf("performance", "ram", "low", "fps", "lag", "reduced motion", "blur", "battery")),
        SettingsSearchEntry("sys_reset", "Autosave, Guides & Reset", "Grid, safe guides, restore default layout", EditorToolTarget.SYSTEM, listOf("system", "reset", "default", "autosave", "grid", "safe guides", "restore"))
    )

    fun search(query: String): List<SettingsSearchEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        return entries
            .mapNotNull { entry ->
                val haystack = buildString {
                    append(entry.title.lowercase()).append(' ')
                    append(entry.subtitle.lowercase()).append(' ')
                    append(entry.target.label.lowercase()).append(' ')
                    append(entry.keywords.joinToString(" ").lowercase())
                }
                val matchCount = tokens.count { haystack.contains(it) }
                if (matchCount == tokens.size) {
                    val titleBonus = if (entry.title.lowercase().contains(q)) 10 else 0
                    val prefixBonus = if (entry.title.lowercase().startsWith(q)) 5 else 0
                    entry to (matchCount * 3 + titleBonus + prefixBonus)
                } else {
                    null
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
