package io.github.bozkow.vibevisualizer.lyrics

/** Keep supplied identity/URLs verbatim; validation never manufactures a different profile target. */
fun contributorUrl(person: Person): String? = person.url?.takeIf {
    runCatching { java.net.URI(it).let { u -> u.scheme in setOf("https", "http") && !u.host.isNullOrEmpty() && u.userInfo == null } }.getOrDefault(false)
}
fun attributionSources(c: Credit): List<Credit> = (listOf(c) + c.additional.flatMap(::attributionSources)).distinctBy {
    listOf(it.source, it.maker?.username, it.maker?.url, it.uploader?.username, it.uploader?.url)
}
fun attributionPeople(c: Credit): List<Pair<String, Person>> = attributionSources(c).flatMap { source ->
    when (source.source) {
        "spicy_lyrics" -> listOfNotNull(source.maker?.let { "Made by" to it }, source.uploader?.let { "Uploaded by" to it })
        "unison" -> listOfNotNull(source.uploader?.let { "Synced by" to it })
        else -> emptyList()
    }
}.distinctBy { listOf(it.first, it.second.username, it.second.url) }
fun providerName(source: String?, names: Map<String,String>): String =
    if (source.isNullOrBlank() || source == "unknown") "Unknown source" else names[source] ?: source
