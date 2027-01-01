package com.alforjadigital.ultimategallery.data.folders

/**
 * How the system's folder picker names a folder: `primary:Pictures/Trips` for the internal storage and
 * `1234-ABCD:Pictures/Trips` for a memory card.
 */
object DeviceFolderIds {
    private val INTERNAL = Regex("/storage/emulated/\\d+/(.+)")
    private val CARD = Regex("/storage/([^/]+)/(.+)")

    /** The identifier of the folder at the absolute [path], or null when the picker can't reach it. */
    fun of(path: String): String? {
        INTERNAL.matchEntire(path)?.let { return "primary:" + DeviceHidingRules.normalize(it.groupValues[1]) }
        val (volume, rest) = CARD.matchEntire(path)?.destructured ?: return null
        if (volume == "emulated" || volume == "self") return null
        return "$volume:" + DeviceHidingRules.normalize(rest)
    }

    /** True when access to the folder [granted] reaches [folder]: the same one or one inside. Storage ignores case. */
    fun covers(granted: String, folder: String): Boolean =
        folder.equals(granted, ignoreCase = true) || folder.startsWith(granted.removeSuffix("/") + "/", ignoreCase = true)
}
