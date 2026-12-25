package io.github.beppe2880.opencodemobile.core.data.events

/** Whether the system asks apps to save data now: Data Saver on a metered network, Low Data Mode on iOS. */
internal fun interface DataSaver {
    suspend fun isOn(): Boolean
}
