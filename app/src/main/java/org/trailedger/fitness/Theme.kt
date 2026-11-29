package org.trailedger.fitness

import androidx.compose.runtime.Composable

/** App-level alias so screens keep using the shared design-system theme. */
@Composable
fun TrailLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    org.trailedger.core.designsystem.TrailLedgerTheme(darkTheme, content)
}
