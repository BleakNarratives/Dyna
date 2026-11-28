package com.example.core.helper

/**
 * Case-sensitive privilege tiers governed by `/.hidefiles`.
 */
enum class HidePrivilege {
    OPERATOR,
    READ_ONLY,
    SEALED
}

data class HidefilesPolicy(
    val hiddenExactNames: Set<String> = emptySet(),
    val privileges: Map<String, HidePrivilege> = emptyMap(),
    val wormholes: Map<String, String> = emptyMap()
) {
    /**
     * Strictly case-sensitive visibility check (`crypt` != `Crypt`, `/.hidefiles` != `/.Hidefiles`).
     */
    fun isHidden(pathOrName: String): Boolean = hiddenExactNames.contains(pathOrName)

    /**
     * Strictly case-sensitive privilege lookup. Defaults to [HidePrivilege.OPERATOR] if unlisted.
     */
    fun privilegeFor(pathOrName: String): HidePrivilege =
        privileges[pathOrName] ?: HidePrivilege.OPERATOR
}

/**
 * Parses and enforces exact case-sensitive `/.hidefiles` rules across vault documents,
 * Google Drive pulls, Sherpa folder scouting, and wormhole remote aliases.
 *
 * Directive syntax (strictly case-sensitive):
 * - `hide: crypt`
 * - `privilege: crypt -> SEALED`
 * - `privilege: MRD.txt -> READ_ONLY`
 * - `wormhole: Crypt -> mega:MEBOARD_Crypt`
 */
object HidefilesPolicyEngine {
    const val CANONICAL_FILENAME = "/.hidefiles"

    fun parse(content: String?): HidefilesPolicy {
        if (content.isNullOrBlank()) return HidefilesPolicy()
        val hidden = linkedSetOf<String>()
        val privs = linkedMapOf<String, HidePrivilege>()
        val wormholes = linkedMapOf<String, String>()

        content.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach

            when {
                line.startsWith("hide:") -> {
                    val target = line.removePrefix("hide:").trim()
                    if (target.isNotEmpty()) hidden += target
                }
                line.startsWith("privilege:") -> {
                    val rhs = line.removePrefix("privilege:").trim()
                    val parts = rhs.split("->", limit = 2)
                    if (parts.size == 2) {
                        val target = parts[0].trim()
                        val tier = parts[1].trim()
                        val resolved = HidePrivilege.entries.firstOrNull { it.name == tier }
                        if (target.isNotEmpty() && resolved != null) {
                            privs[target] = resolved
                        }
                    }
                }
                line.startsWith("wormhole:") -> {
                    val rhs = line.removePrefix("wormhole:").trim()
                    val parts = rhs.split("->", limit = 2)
                    if (parts.size == 2) {
                        val alias = parts[0].trim()
                        val target = parts[1].trim()
                        if (alias.isNotEmpty() && target.isNotEmpty()) {
                            wormholes[alias] = target
                        }
                    }
                }
            }
        }
        return HidefilesPolicy(
            hiddenExactNames = hidden,
            privileges = privs,
            wormholes = wormholes
        )
    }

    /**
     * Enforces non-destructive default: returns true only when target does not yet exist,
     * has identical content, or explicit overwrite authorization was granted.
     */
    fun requiresOverwriteConfirmation(
        existingContent: String?,
        incomingContent: String,
        explicitPermissionGranted: Boolean
    ): Boolean {
        if (existingContent == null) return false
        if (existingContent == incomingContent) return false
        return !explicitPermissionGranted
    }
}
