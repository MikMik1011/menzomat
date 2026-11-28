package st.misa.menzomat

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import st.misa.menzomat.di.androidPlatformModule
import st.misa.menzomat.di.sharedModule

open class MenzomatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MenzomatApplication)
            modules(listOf(sharedModule, androidPlatformModule) + extraModules())
        }
    }

    /** Loaded last, so a build type can replace a binding (the mock build swaps the NFC reader). */
    protected open fun extraModules(): List<Module> = emptyList()
}
