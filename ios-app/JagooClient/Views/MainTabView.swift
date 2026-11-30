import SwiftUI

struct MainTabView: View {
    @EnvironmentObject var store: JagooStore

    var body: some View {
        ZStack(alignment: .bottom) {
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
