import SwiftUI
import Network

final class JagooNetworkMonitor: ObservableObject {
    @Published var isConnected: Bool = true
    @Published var justReconnected: Bool = false

    private let monitor = NWPathMonitor()
    private let queue = DispatchQueue(label: "com.jagoo.ios.network")
    private var wasOffline = false

    init() {
        monitor.pathUpdateHandler = { [weak self] path in
            let online = (path.status == .satisfied)
            DispatchQueue.main.async {
                guard let self else { return }
                if !online {
                    self.wasOffline = true
                    self.justReconnected = false
                } else if self.wasOffline {
                    self.wasOffline = false
                    self.justReconnected = true
                    DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                        self.justReconnected = false
                    }
                }
                self.isConnected = online
            }
        }
        monitor.start(queue: queue)
    }

    deinit {
        monitor.cancel()
    }
}

struct MainTabView: View {
    @EnvironmentObject var store: JagooStore
    @StateObject private var network = JagooNetworkMonitor()

    var body: some View {
        ZStack(alignment: .bottom) {
            VStack(spacing: 0) {
                if !network.isConnected {
                    Text("Sin conexión a internet — reconectando automáticamente…")
                        .font(.caption.bold())
                        .foregroundColor(JagooTheme.greenDark)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(Color(red: 1.0, green: 0.84, blue: 0.0))
                } else if network.justReconnected {
                    Text("✓ Conexión restablecida")
                        .font(.caption.bold())
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(JagooTheme.greenDark)
                }

                Group {
                    switch store.selectedTab {
                    case 0: HomeView()
                    case 1: SearchView()
                    case 2: OrdersView()
                    case 3: CartView()
                    default: ProfileView()
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            .padding(.bottom, 76)

            floatingBottomBar
        }
        .background(JagooTheme.background.ignoresSafeArea())
    }

    private var floatingBottomBar: some View {
        HStack(spacing: 4) {
            tabButton(index: 0, icon: "house.fill", title: "Inicio")
            tabButton(index: 1, icon: "magnifyingglass", title: "Buscar")
            tabButton(index: 2, icon: "doc.text.fill", title: "Pedidos")
            tabButton(index: 3, icon: "cart.fill", title: "Carrito", badge: store.cartCount)
            tabButton(index: 4, icon: "person.fill", title: "Perfil")
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .background(Color.white)
        .clipShape(Capsule())
        .shadow(color: .black.opacity(0.12), radius: 14, y: 4)
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }

    private func tabButton(index: Int, icon: String, title: String, badge: Int = 0) -> some View {
        let isSelected = store.selectedTab == index
        return Button {
            store.selectedTab = index
        } label: {
            VStack(spacing: 3) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: icon)
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundColor(isSelected ? JagooTheme.greenDark : .gray)
                    if badge > 0 {
                        Text("\(badge)")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1)
                            .background(Color.red)
                            .clipShape(Capsule())
                            .offset(x: 10, y: -6)
                    }
                }
                Text(title)
                    .font(.system(size: 10, weight: isSelected ? .bold : .medium))
                    .foregroundColor(isSelected ? JagooTheme.greenDark : .gray)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
            .background(isSelected ? JagooTheme.greenSoft : Color.clear)
            .clipShape(Capsule())
        }
    }
}
