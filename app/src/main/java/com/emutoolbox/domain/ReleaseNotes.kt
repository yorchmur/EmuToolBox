package com.emutoolbox.domain

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** Only this much of a release's notes, in characters, is scanned for links. */
const val MAX_NOTES_SCAN_CHARS = 64 * 1024

/** At most this many APK links are taken from one release's notes. */
const val MAX_NOTE_LINKS = 20

/** The registrable domain whose hosts may serve APKs linked from Eden release notes. */
private const val NOTE_LINK_DOMAIN = "eden-emu.dev"

/** Ends at whitespace or a character that closes Markdown links, HTML attributes or angle-bracket links. */
private val HTTPS_CANDIDATE = Regex("""https://[^\s()<>\[\]"']+""")

/**
 * The APKs a release's notes link to, for Eden releases that attach no files. The notes are untrusted
 * free text, so a link is kept only when it is https, its host is `eden-emu.dev` or a subdomain of it,
 * it has no port, user-info, query or fragment, and its path ends in `.apk`, ignoring case. Only the
 * first [MAX_NOTES_SCAN_CHARS] characters are scanned; links keep note order, repeats are dropped, and
 * at most [MAX_NOTE_LINKS] are returned. Each file is named after the URL's last path segment.
 */
fun extractNoteApkLinks(body: String?): List<ReleaseAsset> {
    if (body.isNullOrEmpty()) return emptyList()
    val scanned = if (body.length > MAX_NOTES_SCAN_CHARS) body.substring(0, MAX_NOTES_SCAN_CHARS) else body
    val seen = mutableSetOf<String>()
    val links = mutableListOf<ReleaseAsset>()
    for (match in HTTPS_CANDIDATE.findAll(scanned)) {
        val url = match.value
        val name = apkNameOf(url) ?: continue
        if (!seen.add(url)) continue
        links += ReleaseAsset(name, url)
        if (links.size == MAX_NOTE_LINKS) break
    }
    return links
}

/** The file name of an acceptable APK link, or null when [url] breaks any rule. */
private fun apkNameOf(url: String): String? {
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return null
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    if (host != NOTE_LINK_DOMAIN && !host.endsWith(".$NOTE_LINK_DOMAIN")) return null
    if (uri.port != -1 || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
    val path = uri.rawPath ?: return null
    if (!path.lowercase(Locale.ROOT).endsWith(".apk")) return null
    val name = path.substringAfterLast('/')
    return name.takeIf { it.length > ".apk".length }
}
