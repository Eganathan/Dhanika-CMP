import Shared
import SwiftUI
import UIKit
import WidgetKit

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate

    init() {
        let store = SnapshotStore(appGroup: "group.dev.eknath.dhanika")
        WidgetUpdatesKt.startWidgetUpdates { snapshots in
            store.save(snapshots)
            WidgetCenter.shared.reloadAllTimelines()
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView().onOpenURL { url in AppActionsKt.openAction(action: url.host()) } // a button in the widget
        }
    }
}

/// SwiftUI has no call for app shortcuts, so they arrive through the two UIKit delegates.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        configurationForConnecting session: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        // The app was closed.
        if let item = options.shortcutItem { AppActionsKt.openAction(action: item.type) }
        let configuration = UISceneConfiguration(name: nil, sessionRole: session.role)
        configuration.delegateClass = SceneDelegate.self
        return configuration
    }
}

final class SceneDelegate: NSObject, UIWindowSceneDelegate {
    // The app was already open.
    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor item: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        AppActionsKt.openAction(action: item.type)
        completionHandler(true)
    }
}
