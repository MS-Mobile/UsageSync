package com.msmobile.usagesync.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.msmobile.usagesync.today.DeviceAccent

private val LightColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Snow,
    secondaryContainer = MistDeep,
    onSecondaryContainer = Ink,
    background = Mist,
    onBackground = Ink,
    surface = Mist,
    onSurface = Ink,
    surfaceVariant = MistDeep,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Snow,
    surfaceContainerHigh = Snow,
    error = AlertLight,
    onError = Snow,
    errorContainer = AlertTintLight,
    onErrorContainer = Ink,
)

private val DarkColorScheme = darkColorScheme(
    primary = Mist,
    onPrimary = Ink,
    secondaryContainer = NightDeep,
    onSecondaryContainer = Mist,
    background = Night,
    onBackground = Mist,
    surface = Night,
    onSurface = Mist,
    surfaceVariant = NightDeep,
    onSurfaceVariant = MistMuted,
    surfaceContainerLowest = NightCard,
    surfaceContainerHigh = NightCard,
    error = AlertDark,
    onError = Ink,
    errorContainer = AlertTintDark,
    onErrorContainer = Mist,
)

/** Fixed colors on purpose: ochre always means a phone and blue always means a tablet. */
@Composable
fun UsageSyncTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content,
    )
}

private val topAppColors = listOf(ThirdGreen, FourthViolet, FifthMauve)

/** Color of the app at [rank], starting at 0. Apps after the top ones, and null, share a neutral color. */
fun appColor(rank: Int?): Color = rank?.let(topAppColors::getOrNull) ?: OtherGray

val DeviceAccent.color: Color
    get() = when (this) {
        DeviceAccent.PHONE -> PhoneOchre
        DeviceAccent.TABLET -> TabletBlue
        DeviceAccent.THIRD -> ThirdGreen
        DeviceAccent.FOURTH -> FourthViolet
        DeviceAccent.FIFTH -> FifthMauve
        DeviceAccent.OTHER -> OtherGray
    }
