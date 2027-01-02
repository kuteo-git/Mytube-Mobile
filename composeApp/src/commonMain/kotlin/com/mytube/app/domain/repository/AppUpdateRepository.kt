package com.mytube.app.domain.repository

import com.mytube.app.domain.model.AppRelease

/** This app's releases, as its own repository on GitHub publishes them. */
interface AppUpdateRepository {

    /** The newest release. Throws when GitHub does not answer. */
    suspend fun latest(): AppRelease

    /** The last release somebody answered on this device, Update or Later; 0 for none. */
    suspend fun answeredCode(): Int

    suspend fun setAnsweredCode(code: Int)
}
