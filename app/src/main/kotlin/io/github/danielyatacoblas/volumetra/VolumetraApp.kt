package io.github.danielyatacoblas.volumetra

import android.app.Application

class VolumetraApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
