import SwiftUI
import MapKit

struct OrdersView: View {
    @EnvironmentObject var store: JagooStore
    @State private var driverLocation: DriverLocationPoint?
    @State private var mapRegion = MKCoordinateRegion(
        center: CLLocationCoordinate2D(latitude: -0.1807, longitude: -78.4678),
        span: MKCoordinateSpan(latitudeDelta: 0.015, longitudeDelta: 0.015)
    )
    @State private var ratingOrder: OrderRecord?
    @State private var restaurantStars: Int = 5
    @State private var courierStars: Int = 5
    @State private var ratingComment: String = ""
    @State private var ratingSubmittedIds: Set<String> = []
    @State private var isSubmittingRating = false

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
                                VStack(spacing: 10) {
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

                                    if order.status.lowercased() == "delivered", !ratingSubmittedIds.contains(order.id) {
                                        Button {
                                            restaurantStars = 5
                                            courierStars = 5
                                            ratingComment = ""
                                            ratingOrder = order
                                        } label: {
                                            Label("Calificar pedido", systemImage: "star.fill")
                                                .font(.caption.bold())
                                                .foregroundColor(JagooTheme.greenDark)
                                                .frame(maxWidth: .infinity)
                                                .padding(.vertical, 8)
                                                .background(JagooTheme.yellow.opacity(0.35))
                                                .clipShape(Capsule())
                                        }
                                    }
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
            .refreshable {
                await store.refreshOrders()
                await refreshLiveDriverLocation()
            }
            .task(id: store.activeOrder?.id) {
                while !Task.isCancelled, store.activeOrder != nil {
                    await refreshLiveDriverLocation()
                    try? await Task.sleep(nanoseconds: 8_000_000_000)
                    await store.refreshOrders()
                }
            }
            .sheet(item: $ratingOrder) { order in
                NavigationStack {
                    Form {
                        Section("Negocio (\(order.restaurantName))") {
                            starPicker(selection: $restaurantStars)
                        }
                        Section("Repartidor") {
                            starPicker(selection: $courierStars)
                        }
                        Section("Comentario opcional") {
                            TextField("¿Qué tal estuvo tu pedido?", text: $ratingComment, axis: .vertical)
                                .lineLimit(3...5)
                        }
                    }
                    .navigationTitle("Calificar \(order.shortCode)")
                    .navigationBarTitleDisplayMode(.inline)
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cancelar") { ratingOrder = nil }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button(isSubmittingRating ? "Enviando..." : "Enviar") {
                                Task {
                                    isSubmittingRating = true
                                    let ok = await store.submitOrderRating(
                                        orderId: order.id,
                                        restaurantStars: restaurantStars,
                                        courierStars: courierStars,
                                        comment: ratingComment
                                    )
                                    isSubmittingRating = false
                                    if ok {
                                        ratingSubmittedIds.insert(order.id)
                                        ratingOrder = nil
                                    }
                                }
                            }
                            .disabled(isSubmittingRating)
                        }
                    }
                }
                .presentationDetents([.medium])
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private func refreshLiveDriverLocation() async {
        guard let active = store.activeOrder else {
            driverLocation = nil
            return
        }
        if ["picked_up", "on_the_way"].contains(active.status.lowercased()),
           let loc = await store.fetchDriverLocation(orderId: active.id) {
            driverLocation = loc
            mapRegion.center = CLLocationCoordinate2D(latitude: loc.lat, longitude: loc.lng)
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

            // Mapa en vivo con ubicación del repartidor (MapKit)
            if ["picked_up", "on_the_way"].contains(order.status.lowercased()) {
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Label("Repartidor en vivo", systemImage: "location.fill")
                            .font(.caption.bold())
                            .foregroundColor(JagooTheme.greenDark)
                        Spacer()
                        Text(driverLocation == nil ? "Buscando señal GPS..." : "Actualizado en tiempo real")
                            .font(.caption2)
                            .foregroundColor(JagooTheme.textSecondary)
                    }

                    let pins = driverLocation.map { [$0] } ?? []
                    Map(coordinateRegion: $mapRegion, annotationItems: pins) { point in
                        MapAnnotation(coordinate: CLLocationCoordinate2D(latitude: point.lat, longitude: point.lng)) {
                            VStack(spacing: 2) {
                                Image(systemName: "bicycle.circle.fill")
                                    .font(.title)
                                    .foregroundColor(JagooTheme.greenDark)
                                    .background(Circle().fill(JagooTheme.yellow).padding(2))
                                Text("Repartidor")
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 6)
                                    .padding(.vertical, 2)
                                    .background(Color.white)
                                    .clipShape(Capsule())
                                    .shadow(radius: 2)
                            }
                        }
                    }
                    .frame(height: 190)
                    .clipShape(RoundedRectangle(cornerRadius: 16))
                }
                .padding(14)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 18))
            }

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

    private func starPicker(selection: Binding<Int>) -> some View {
        HStack(spacing: 10) {
            ForEach(1...5, id: \.self) { star in
                Button {
                    selection.wrappedValue = star
                } label: {
                    Image(systemName: star <= selection.wrappedValue ? "star.fill" : "star")
                        .font(.title2)
                        .foregroundColor(JagooTheme.yellow)
                }
                .buttonStyle(.plain)
            }
        }
        .padding(.vertical, 4)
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
        case "accepted", "confirmed", "preparing": return "En preparación"
        case "ready": return "Listo para recoger"
        case "picked_up", "on_the_way": return "Repartidor en camino"
        case "delivered": return "Entregado"
        case "cancelled", "rejected": return "Cancelado"
        default: return raw.capitalized
        }
    }
}
