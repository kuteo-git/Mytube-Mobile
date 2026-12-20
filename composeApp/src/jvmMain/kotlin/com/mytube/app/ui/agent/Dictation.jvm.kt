package com.mytube.app.ui.agent

import androidx.compose.runtime.Composable

/** None: the jvm target exists only to run tests. */
@Composable
actual fun rememberDictation(languageCode: String): Dictation? = null
