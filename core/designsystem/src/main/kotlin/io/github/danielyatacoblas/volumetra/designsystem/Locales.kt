package io.github.danielyatacoblas.volumetra.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalLocale
import java.util.Locale

/** Locale the UI is shown in (per-app language or the system one); use it for number formatting. */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalLocale.current.platformLocale
