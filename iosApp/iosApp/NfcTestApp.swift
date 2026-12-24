import SwiftUI
import Shared

@main
struct NfcTestApp: App {
    var body: some Scene {
        WindowGroup { ScanView() }
    }
}

struct ScanView: View {
    @State private var probe = CardProbe()
    @State private var report: ProbeReport?

    var body: some View {
        VStack(spacing: 16) {
            ScrollView {
                if let report {
                    VStack(alignment: .leading, spacing: 16) {
                        Label(report.title, systemImage: report.isRead ? "checkmark.circle.fill" : "xmark.circle.fill")
                            .font(.headline)
                            .foregroundStyle(report.isRead ? .green : .red)
                        Text(report.details)
                        Text(report.log).font(.caption.monospaced())
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .textSelection(.enabled)
                }
            }
            Button("Scan") {
                report = nil
                probe.scan { report = $0 }
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
        }
        .padding()
    }
}
