import Shared
import SwiftUI
import Translation
import WidgetKit

@main
struct iOSApp: App {
    @State private var translated = ""
    @State private var translating = false

    var body: some Scene {
        WindowGroup {
            ComposeView(translate: { text in
                translated = text
                translating = true
            })
                .ignoresSafeArea()
                .modifier(SystemTranslation(isPresented: $translating, text: translated))
                // Links from the home screen widget.
                .onOpenURL { url in AppLinksKt.openLink(url: url.absoluteString) }
        }
    }
}

/// Hosts the shared Compose UI (`MainViewController` in the `shared` Gradle module).
struct ComposeView: UIViewControllerRepresentable {
    let translate: (String) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(
            reloadWidgets: { WidgetCenter.shared.reloadAllTimelines() },
            translate: SystemTranslation.available ? translate : nil
        )
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

/// "Translate" of the text selection menu: Apple's own translation sheet, a popover on iPad.
struct SystemTranslation: ViewModifier {
    @Binding var isPresented: Bool
    let text: String

    static var available: Bool {
        if #available(iOS 17.4, *) { return true }
        return false
    }

    func body(content: Content) -> some View {
        if #available(iOS 17.4, *) {
            content.translationPresentation(isPresented: $isPresented, text: text, attachmentAnchor: .point(.center))
        } else {
            content
        }
    }
}
