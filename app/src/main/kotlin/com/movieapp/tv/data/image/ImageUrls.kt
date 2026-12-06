package com.movieapp.tv.data.image

/**
 * Hosts wsrv.nl rejects with "Domain or TLD blocked by policy" (HTTP 400). These go
 * through Photon instead. Check a new image host against both proxies before adding
 * a source that uses it.
 */
private val IMAGE_PROXY_BLOCKED_HOSTS = listOf("phimimg.com")

private const val WSRV_PROXY = "https://wsrv.nl/"

/** WordPress Photon takes the source as a path, not a `url=` parameter. */
private const val PHOTON_PROXY = "https://i0.wp.com/"

/** Display widths the UI asks for; the proxies resize to these so a card never decodes full-size artwork. */
const val CARD_IMAGE_WIDTH = 320
const val BACKDROP_IMAGE_WIDTH = 1280
const val BACKDROP_IMAGE_QUALITY = 60

private val URL_SCHEME = Regex("^https?://")

/**
 * Resizes and transcodes an absolute image url through an image proxy. The source CDNs
 * cannot resize. Returns an empty string unchanged so callers can show a placeholder.
 */
fun sizedImageUrl(absoluteUrl: String, width: Int, quality: Int = 70): String {
  if (absoluteUrl.isEmpty()) return ""
  val src = absoluteUrl.replaceFirst(URL_SCHEME, "")
  if (IMAGE_PROXY_BLOCKED_HOSTS.any { src.startsWith(it) }) {
    // Photon ignores the source's own query string, which would also collide with the
    // resize parameters. `ssl=1` makes it fetch the source over https.
    val path = src.substringBefore('?')
    return "${PHOTON_PROXY}$path?w=$width&quality=$quality&ssl=1"
  }
  return "${WSRV_PROXY}?url=${encodeUriComponent(src)}&w=$width&q=$quality&output=webp"
}

/** JavaScript's encodeURIComponent: keeps `A-Z a-z 0-9 - _ . ! ~ * ' ( )`, percent-encodes UTF-8 for the rest. */
internal fun encodeUriComponent(value: String): String = buildString {
  for (byte in value.toByteArray(Charsets.UTF_8)) {
    val char = (byte.toInt() and 0xFF).toChar()
    if (char.isLetterOrDigit() && char.code < 128 || char in "-_.!~*'()") append(char)
    else append('%').append("%02X".format(byte.toInt() and 0xFF))
  }
}
