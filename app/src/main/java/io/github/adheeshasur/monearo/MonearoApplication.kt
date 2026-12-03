package io.github.adheeshasur.monearo

import android.app.Application
import io.github.adheeshasur.monearo.di.AppContainer
import io.github.adheeshasur.monearo.di.DefaultAppContainer

/**
 * Application entry point for Monearo hosting the manual DI container without
 * network, analytics, or third-party tracking initialization.
 */
class MonearoApplication : Application() {

    val appContainer: AppContainer by lazy { DefaultAppContainer(this) }
}
