import SwiftUI

struct OrdersView: View {
    @EnvironmentObject var store: JagooStore

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    Text("Pedidos")
                        .font(.title2.bold())
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 14)
                        .background(JagooTheme.greenDark.ignoresSafeArea(edges: .top))

                    if let active = store.activeOrder {
                        activeOrderHero(active)
                            .padding(.horizontal, 16)
                    }

                    if store.orders.isEmpty {
                        VStack(spacing: 10) {
                            Image(systemName: "doc.text.magnifyingglass")
                                .font(.system(size: 46))
                                .foregroundColor(JagooTheme.greenDark)
                            Text("Aún no tienes pedidos")
                                .font(.headline)
                            Text("Cuando realices tu primer pedido podrás seguirlo en tiempo real aquí.")
                                .font(.caption)
                                .foregroundColor(JagooTheme.textSecondary)
                                .multilineTextAlignment(.center)
                        }
                        .padding(32)
                    } else {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Historial reciente")
                                .font(.headline.bold())
                                .padding(.horizontal, 16)

                            ForEach(store.orders) { order in
                                HStack {
                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(order.restaurantName)
                                            .font(.subheadline.bold())
                                        Text("\(order.shortCode) • \(statusLabel(order.status))")
                                            .font(.caption)
                                            .foregroundColor(JagooTheme.textSecondary)
                                    }
                                    Spacer()
                                    Text(String(format: "$%.2f", order.total))
                                        .font(.subheadline.bold())
                                        .foregroundColor(JagooTheme.greenDark)
                                }
                                .padding(14)
                                .background(Color.white)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                                .padding(.horizontal, 16)
                            }
                        }
                        .padding(.bottom, 24)
                    }
                }
            }
            .background(JagooTheme.background)
            .refreshable { await store.refreshOrders() }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func activeOrderHero(_ order: OrderRecord) -> some View {
        VStack(spacing: 14) {
            HStack(spacing: 14) {
                VStack(spacing: 2) {
                    Text("25")
                        .font(.title.bold())
                    Text("min")
                        .font(.caption.bold())
                }
                .foregroundColor(JagooTheme.greenDark)
                .frame(width: 68, height: 68)
                .background(JagooTheme.yellow)
                .clipShape(RoundedRectangle(cornerRadius: 16))

                VStack(alignment: .leading, spacing: 4) {
                    Text(statusLabel(order.status))
                        .font(.caption.bold())
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(JagooTheme.yellow.opacity(0.9))
                        .foregroundColor(JagooTheme.greenDark)
                        .clipShape(Capsule())

                    Text(order.restaurantName)
                        .font(.headline.bold())
                        .foregroundColor(.white)
                    Text("Pedido \(order.shortCode) • $\(String(format: "%.2f", order.total))")
                        .font(.caption)
                        .foregroundColor(.white.opacity(0.85))
                }
                Spacer()
            }
            .padding(16)
            .background(
                LinearGradient(
                    colors: [JagooTheme.greenDark, JagooTheme.greenMid],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            )
            .clipShape(RoundedRectangle(cornerRadius: 20))

            HStack {
                stepBadge(icon: "storefront.fill", title: "Cocina/Tienda", active: true)
                Spacer()
                stepBadge(icon: "bicycle", title: "Repartidor", active: ["picked_up", "on_the_way", "delivered"].contains(order.status))
                Spacer()
                stepBadge(icon: "house.fill", title: "Tu puerta", active: order.status == "delivered")
            }
            .padding(16)
            .background(Color.white)
            .clipShape(RoundedRectangle(cornerRadius: 18))
        }
    }

    private func stepBadge(icon: String, title: String, active: Bool) -> some View {
        VStack(spacing: 6) {
            Image(systemName: icon)
                .foregroundColor(active ? JagooTheme.greenDark : .gray)
                .frame(width: 42, height: 42)
                .background(active ? JagooTheme.yellow : Color.gray.opacity(0.15))
                .clipShape(Circle())
            Text(title)
                .font(.caption2.bold())
                .foregroundColor(active ? JagooTheme.greenDark : .gray)
        }
    }

    private func statusLabel(_ raw: String) -> String {
        switch raw.lowercased() {
        case "pending": return "Esperando confirmación"
        case "confirmed", "preparing": return "En preparación"
        case "ready": return "Listo para recoger"
        case "picked_up", "on_the_way": return "Repartidor en camino"
        case "delivered": return "Entregado"
        case "cancelled", "rejected": return "Cancelado"
        default: return raw.capitalized
        }
    }
}
