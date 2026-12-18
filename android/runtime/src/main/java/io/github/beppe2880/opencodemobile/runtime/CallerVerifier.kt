package io.github.beppe2880.opencodemobile.runtime

import android.content.pm.PackageManager

/**
 * Accepts a request only from [clientPackage]: the sender's UID must belong to it and it must
 * be signed with this app's key. The bind permission already requires the key; this also
 * rejects other apps signed with it.
 */
class CallerVerifier(
    private val clientPackage: String,
    private val packagesForUid: (Int) -> Array<String>?,
    private val uidOf: (String) -> Int?,
    private val signedLikeThisApp: (String) -> Boolean,
) {
    fun isTrusted(uid: Int): Boolean {
        if (uid < 0) return false
        if (packagesForUid(uid)?.contains(clientPackage) != true) return false
        if (uidOf(clientPackage) != uid) return false
        return signedLikeThisApp(clientPackage)
    }

    companion object {
        fun from(packageManager: PackageManager, ownPackage: String, clientPackage: String) = CallerVerifier(
            clientPackage = clientPackage,
            packagesForUid = packageManager::getPackagesForUid,
            uidOf = { runCatching { packageManager.getPackageUid(it, 0) }.getOrNull() },
            signedLikeThisApp = { packageManager.checkSignatures(ownPackage, it) == PackageManager.SIGNATURE_MATCH },
        )
    }
}
