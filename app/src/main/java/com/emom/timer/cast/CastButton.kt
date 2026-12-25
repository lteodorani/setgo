package com.emom.timer.cast

import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory

/** The standard Cast button. It exists only as a View and needs an AppCompat theme. */
@Composable
fun CastButton() {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    key(dark) {
        AndroidView(
            factory = { context ->
                val theme =
                    if (dark) androidx.appcompat.R.style.Theme_AppCompat
                    else androidx.appcompat.R.style.Theme_AppCompat_Light
                MediaRouteButton(ContextThemeWrapper(context, theme)).also {
                    CastButtonFactory.setUpMediaRouteButton(context.applicationContext, it)
                }
            },
            modifier = Modifier.size(48.dp),
        )
    }
}
