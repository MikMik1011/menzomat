package st.misa.menzomat.mock

import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import st.misa.menzomat.MenzomatApplication
import st.misa.menzomat.card.domain.nfc.NfcReader

/** The mock build: everything is the real app except the NFC reader, which replays dumps (see [ReplayNfcReader]). */
class MockApplication : MenzomatApplication() {
    override fun extraModules(): List<Module> = listOf(
        module { single<NfcReader> { ReplayNfcReader(androidContext()) } },
    )
}
