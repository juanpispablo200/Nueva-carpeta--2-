import SwiftUI

@main
struct JagooClientApp: App {
    @StateObject private var store = JagooStore()
    @StateObject private var locationManager = LocationManager()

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
            .preferredColorScheme(.light)
            .onAppear {
                locationManager.requestLocation()
            }
        }
    }
}
