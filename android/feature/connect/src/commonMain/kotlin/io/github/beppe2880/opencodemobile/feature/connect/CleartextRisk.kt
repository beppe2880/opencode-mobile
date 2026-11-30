package io.github.beppe2880.opencodemobile.feature.connect

import io.github.beppe2880.opencodemobile.core.domain.ServerAddresses

/** See [ServerAddresses.isPublicCleartext]. */
internal fun isPublicCleartext(url: String): Boolean = ServerAddresses.isPublicCleartext(url)
