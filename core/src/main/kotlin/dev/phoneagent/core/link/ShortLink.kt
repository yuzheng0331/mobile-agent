package dev.phoneagent.core.link

interface Resolver {
    /** Returns the 302 Location without following it; failures return null. */
    fun resolve(url: String): String?
}

object XhsShortLink {
    private val notePath = Regex("""(?:^|/)discovery/item/([A-Za-z0-9]+)(?=[/?#]|$)""")

    fun noteId(location: String?): String? =
        location?.let { notePath.find(it)?.groupValues?.get(1) }
}
