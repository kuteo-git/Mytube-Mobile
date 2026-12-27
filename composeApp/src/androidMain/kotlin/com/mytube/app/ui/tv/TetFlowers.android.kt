package com.mytube.app.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import com.mytube.app.R

@Composable
actual fun rememberTetFlowers(): TetFlowers? {
    val peach = painterResource(R.drawable.tet_peach)
    val apricot = painterResource(R.drawable.tet_apricot)
    return remember(peach, apricot) { TetFlowers(peach, apricot) }
}
