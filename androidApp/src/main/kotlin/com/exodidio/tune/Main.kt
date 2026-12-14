package com.exodidio.tune

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.exodidio.tune.ui.vr.ImmersiveVrStageId
import com.exodidio.tune.ui.vr.ImmersiveVrStageScreen
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage

fun mainApp(scope: SpatialAppScope) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            Box(
                modifier = Modifier.windowConstraints(
                    minWidth = 840.dp,
                    minHeight = 560.dp,
                    maxWidth = 1600.dp,
                    maxHeight = 1000.dp,
                ),
            ) {
                (LocalActivity.current as? MainActivity)?.SpatialContent()
            }
        }
    }
    Stage(id = ImmersiveVrStageId) {
        ImmersiveVrStageScreen()
    }
}
