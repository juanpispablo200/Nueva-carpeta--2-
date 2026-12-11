import SwiftUI
import UIKit

/// Tipografía oficial de Jagoo: Poppins para títulos y Helvetica Neue para contenidos.
enum JagooFont {
    static func title(_ size: CGFloat, weight: Font.Weight = .bold) -> Font {
        let name = weight == .semibold ? "Poppins-SemiBold" : "Poppins-Bold"
        if UIFont(name: name, size: size) != nil {
            return .custom(name, size: size)
        }
        return .custom("HelveticaNeue-Bold", size: size)
    }

    static func body(_ size: CGFloat = 14, weight: Font.Weight = .regular) -> Font {
        let name: String = switch weight {
        case .bold, .heavy, .black: "HelveticaNeue-Bold"
        case .semibold, .medium:    "HelveticaNeue-Medium"
        default:                    "HelveticaNeue"
        }
        return .custom(name, size: size)
    }
}

@main
struct JagooClientApp: App {
    @UIApplicationDelegateAdaptor(JagooAppDelegate.self) var appDelegate
    @StateObject private var store = JagooStore()
    @StateObject private var locationManager = LocationManager()
    @StateObject private var pushManager = PushNotificationManager.shared

    init() {
        let titleFont = UIFont(name: "Poppins-Bold", size: 18) ?? UIFont(name: "HelveticaNeue-Bold", size: 18) ?? .boldSystemFont(ofSize: 18)
        let largeTitleFont = UIFont(name: "Poppins-Bold", size: 28) ?? UIFont(name: "HelveticaNeue-Bold", size: 28) ?? .boldSystemFont(ofSize: 28)
        UINavigationBar.appearance().titleTextAttributes = [.font: titleFont]
        UINavigationBar.appearance().largeTitleTextAttributes = [.font: largeTitleFont]
    }

    var body: some Scene {
        WindowGroup {
            Group {
                if store.isAuthenticated {
                    MainTabView()
                } else {
                    AuthView()
                }
            }
            .font(JagooFont.body(14))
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
