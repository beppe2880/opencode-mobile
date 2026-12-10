package io.github.beppe2880.opencodemobile.core.ui.text

import kotlinx.datetime.LocalDate

/** `Nov 9, 2026` in the device language (medium date style). */
expect fun formatMediumDate(date: LocalDate): String

/** `Sep 30` in the device language: the month and day, without the year. */
expect fun formatMonthDay(date: LocalDate): String

/** The time of day of [epochMillis], e.g. `11:29` or `11:29 AM` in the device language (short time style). */
expect fun formatShortTime(epochMillis: Long): String
