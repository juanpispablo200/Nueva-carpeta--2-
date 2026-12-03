import SwiftUI

@main
struct JagooClientApp: App {
    @UIApplicationDelegateAdaptor(JagooAppDelegate.self) var appDelegate
    @StateObject private var store = JagooStore()
    @StateObject private var locationManager = LocationManager()
    @StateObject private var pushManager = PushNotificationManager.shared

    var body: some Scene {
        WindowGroup {
            Group {
                if store.isAuthenticated {
                    MainTabView()
                } else {
                    AuthView()
                }
            }
            .environmentObject(store)
            .environmentObject(locationManager)
            .environmentObject(pushManager)
            .preferredColorScheme(.light)
            .onAppear {
                locationManager.requestLocation()
                pushManager.refreshStatus()
            }
            .onChange(of: store.isAuthenticated) { authed in
                if authed {
                    pushManager.requestAuthorizationAndRegister()
                    Task { await pushManager.syncTokenToSupabase() }
                }
            }
        }
    }
}
