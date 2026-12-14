package st.misa.menzomat

import android.app.Application
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import st.misa.menzomat.di.androidPlatformModule
import st.misa.menzomat.di.sharedModule
import st.misa.menzomat.widget.MenzomatWidgets
import st.misa.menzomat.widget.WidgetRefreshReceiver
import st.misa.menzomat.widget.widgetPickerReceivers

open class MenzomatApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MenzomatApplication)
            modules(listOf(sharedModule, androidPlatformModule) + extraModules())
        }
        MenzomatWidgets.install(this, WidgetRefreshReceiver::class.java, widgetPickerReceivers)
    }

    /** Loaded last, so a build type can replace a binding (the mock build swaps the NFC reader). */
    protected open fun extraModules(): List<Module> = emptyList()
}
