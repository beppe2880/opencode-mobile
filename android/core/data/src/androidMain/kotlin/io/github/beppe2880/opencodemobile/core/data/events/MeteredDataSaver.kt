package io.github.beppe2880.opencodemobile.core.data.events

import android.net.ConnectivityManager

internal class MeteredDataSaver(private val connectivity: ConnectivityManager) : DataSaver {
    override suspend fun isOn(): Boolean =
        connectivity.isActiveNetworkMetered && connectivity.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
}
