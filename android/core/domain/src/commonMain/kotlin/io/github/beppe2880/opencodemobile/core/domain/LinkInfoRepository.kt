package io.github.beppe2880.opencodemobile.core.domain

/** The page of an issue, a pull request or a commit on GitHub. */
data class GitHubPageRef(val owner: String, val repo: String, val kind: Kind, val ref: String) {
    enum class Kind { Issue, Commit }
}

/** The real title of a [GitHubPageRef] and its state; commits have none. */
data class GitHubPage(val title: String, val state: State? = null) {
    enum class State { Open, Draft, Merged, Closed, Done }
}

/**
 * What public services know about the links of a reply, kept on the device. Nothing is asked for
 * private addresses, with data saver on or with the option off.
 */
interface LinkInfoRepository {
    /** The encoded icon of the site of [url]; null when there is none or it may not be asked. */
    suspend fun siteIcon(url: String): ByteArray?

    /** [page] as GitHub shows it to anyone; null when private, gone or not known now. */
    suspend fun gitHubPage(page: GitHubPageRef): GitHubPage?
}
