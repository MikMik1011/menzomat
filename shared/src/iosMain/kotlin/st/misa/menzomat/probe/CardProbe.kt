package st.misa.menzomat.probe

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.CoreNFC.NFCMiFareDESFire
import platform.CoreNFC.NFCPollingISO14443
import platform.CoreNFC.NFCTagProtocol
import platform.CoreNFC.NFCTagReaderSession
import platform.CoreNFC.NFCTagReaderSessionDelegateProtocol
import platform.Foundation.NSError
import platform.darwin.NSObject
import platform.darwin.dispatch_get_main_queue
import st.misa.menzomat.card.data.nfc.MiFareTag
import st.misa.menzomat.card.data.nfc.describe
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenterProfile
import st.misa.menzomat.card.data.profile.studentcenter.StudentCenters
import st.misa.menzomat.card.domain.model.ProfileSelection
import st.misa.menzomat.card.domain.profile.ProfileRegistry
import st.misa.menzomat.card.domain.profile.ProfileResolver
import st.misa.menzomat.card.domain.profile.Resolution
import st.misa.menzomat.core.data.desfire.CardDumper
import st.misa.menzomat.core.data.desfire.IsoDesfireClient
import st.misa.menzomat.core.domain.desfire.CardDump
import kotlin.coroutines.cancellation.CancellationException

/** What one scan came to. [details] and [log] hold nothing personal, so a screenshot of them can be shared. */
class ProbeReport(val isRead: Boolean, val title: String, val details: String, val log: String)

/**
 * Experiment: can an iPhone read the card at all? One scan runs the app's own reader and decoder over Core NFC and
 * reports what happened. Everything runs on the main thread, the session's callbacks too.
 */
class CardProbe {
    private val scope: CoroutineScope = MainScope()

    /** Core NFC keeps only a weak reference to its delegate, so the scan is held here until it ends. */
    private var scan: Scan? = null

    /** Opens the system's scan sheet; [onReport] is called once, when the scan ends in any way. */
    fun scan(onReport: (ProbeReport) -> Unit) {
        if (scan != null) return
        if (!NFCTagReaderSession.readingAvailable) {
            onReport(ProbeReport(false, "NFC is not available", "No NFC on this device, or the app is signed without the NFC entitlement.", ""))
            return
        }
        scan = Scan(scope) { report ->
            scan = null
            onReport(report)
        }.also { it.begin() }
    }
}

private class Scan(
    private val scope: CoroutineScope,
    private val onEnd: (ProbeReport) -> Unit,
) : NSObject(), NFCTagReaderSessionDelegateProtocol {
    private val log = CommandLog()
    private var reading: Job? = null
    private var hasEnded = false

    fun begin() {
        val session = NFCTagReaderSession(NFCPollingISO14443, this, dispatch_get_main_queue())
        session.alertMessage = "Hold the card to the top of the iPhone"
        session.beginSession()
    }

    override fun tagReaderSessionDidBecomeActive(session: NFCTagReaderSession) = log.add("Session active")

    override fun tagReaderSession(session: NFCTagReaderSession, didDetectTags: List<*>) {
        if (reading != null) return
        val tag = didDetectTags.firstOrNull() as? NFCTagProtocol ?: return
        reading = scope.launch {
            try {
                val dump = read(session, tag)
                session.alertMessage = "Done"
                session.invalidateSession()
                end(reportOf(dump))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                session.invalidateSessionWithErrorMessage("Failed")
                end(isRead = false, title = "Could not read the card", details = "${e::class.simpleName}: ${e.message}")
            }
        }
    }

    /** Also called after the scan ends itself, and then has nothing to add. */
    override fun tagReaderSession(session: NFCTagReaderSession, didInvalidateWithError: NSError) {
        if (hasEnded) return
        reading?.cancel()
        end(isRead = false, title = "Scan ended", details = didInvalidateWithError.describe())
    }

    private suspend fun read(session: NFCTagReaderSession, tag: NFCTagProtocol): CardDump {
        val miFare = tag.asNFCMiFareTag() ?: error("Not a MIFARE tag (Core NFC tag type ${tag.type})")
        val family = if (miFare.mifareFamily == NFCMiFareDESFire) "DESFire" else "not DESFire (family ${miFare.mifareFamily})"
        log.add("Found a MIFARE tag, $family")
        val card = MiFareTag(session, tag, miFare)
        return card.useTransceiver { CardDumper(IsoDesfireClient(log.wrap(it))).dump(card.uid) }
    }

    private fun reportOf(dump: CardDump): ProbeReport {
        val files = dump.apps.flatMap { it.files }
        val filesRead = files.count { it.dataHex != null }
        val lines = mutableListOf("Applications: ${dump.apps.size}", "Files read: $filesRead of ${files.size}")
        val resolver = ProfileResolver(ProfileRegistry(StudentCenters.all.map(::StudentCenterProfile)))
        val resolution = resolver.resolve(dump, ProfileSelection.Auto)
        if (resolution is Resolution.Resolved) {
            val card = resolution.profile.decode(dump)
            lines += "Card: ${resolution.profile.displayName}"
            card.meals?.let { lines += "Meals: ${it.breakfast} / ${it.lunch} / ${it.dinner}" }
            lines += "Fields that could not be decoded: ${card.warnings.size}"
        } else {
            lines += "Card: not recognized"
        }
        val isRead = filesRead > 0
        return ProbeReport(isRead, if (isRead) "The card was read" else "Connected, but nothing was read", lines.joinToString("\n"), log.text)
    }

    private fun end(isRead: Boolean, title: String, details: String) = end(ProbeReport(isRead, title, details, log.text))

    private fun end(report: ProbeReport) {
        if (hasEnded) return
        hasEnded = true
        onEnd(report)
    }
}
