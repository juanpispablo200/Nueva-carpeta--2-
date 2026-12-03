import SwiftUI

struct HomeView: View {
    @EnvironmentObject var store: JagooStore
    @EnvironmentObject var locationManager: LocationManager
    @State private var selectedType: String? = nil

    private let businessTypes: [(key: String, label: String, emoji: String)] = [
        ("restaurante", "Comida", "🍔"),
        ("tienda", "Tiendas", "🛒"),
        ("farmacia", "Farmacia", "💊"),
        ("licoreria", "Licores", "🍷")
    ]

    private var filteredRestaurants: [Restaurant] {
        guard let selectedType else { return store.restaurants }
        return store.restaurants.filter { $0.businessType.lowercased() == selectedType }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    headerView

                    // 4 tiles blancos de tipo de negocio
                    HStack(spacing: 10) {
                        ForEach(businessTypes, id: \.key) { item in
                            let active = selectedType == item.key
                            Button {
                                selectedType = active ? nil : item.key
                            } label: {
                                VStack(spacing: 6) {
                                    Text(item.emoji).font(.system(size: 26))
                                    Text(item.label)
                                        .font(.caption.weight(.bold))
                                        .foregroundColor(active ? .white : JagooTheme.textPrimary)
                                        .lineLimit(1)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 12)
                                .background(active ? JagooTheme.greenDark : Color.white)
                                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                .shadow(color: .black.opacity(0.06), radius: 6, y: 2)
                            }
                        }
                    }
                    .padding(.horizontal, 16)

                    // Ofertas de hoy
                    if !store.promotions.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            HStack {
                                Text("Ofertas de hoy")
                                    .font(.headline.bold())
                                    .foregroundColor(JagooTheme.textPrimary)
                                Spacer()
                                Text("EN VIVO")
                                    .font(.caption2.bold())
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 4)
                                    .background(JagooTheme.yellow)
                                    .foregroundColor(JagooTheme.greenDark)
                                    .clipShape(Capsule())
                            }
                            .padding(.horizontal, 16)

                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 12) {
                                    ForEach(store.promotions) { promo in
                                        VStack(alignment: .leading, spacing: 6) {
                                            Text("-\(promo.discountPercent)%")
                                                .font(.caption.bold())
                                                .padding(.horizontal, 8)
                                                .padding(.vertical, 4)
                                                .background(JagooTheme.yellow)
                                                .foregroundColor(JagooTheme.greenDark)
                                                .clipShape(Capsule())
                                            Text(promo.title)
                                                .font(.subheadline.bold())
                                                .foregroundColor(.white)
                                                .lineLimit(2)
                                            Text(promo.restaurantName)
                                                .font(.caption)
                                                .foregroundColor(.white.opacity(0.85))
                                        }
                                        .frame(width: 210, alignment: .leading)
                                        .padding(14)
                                        .background(
                                            LinearGradient(
                                                colors: [JagooTheme.greenDark, JagooTheme.greenMid],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            )
                                        )
                                        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                                    }
                                }
                                .padding(.horizontal, 16)
                            }
                        }
                    }

                    // Lista de negocios
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text(selectedType == nil ? "Negocios disponibles" : "Filtrado por categoría")
                                .font(.headline.bold())
                                .foregroundColor(JagooTheme.textPrimary)
                            Spacer()
                            if selectedType != nil {
                                Button("Ver todos") { selectedType = nil }
                                    .font(.caption.bold())
                                    .foregroundColor(JagooTheme.greenDark)
                            }
                        }
                        .padding(.horizontal, 16)

                        if store.isLoadingCatalog && store.restaurants.isEmpty {
                            ProgressView("Cargando negocios...")
                                .padding(.vertical, 36)
                                .frame(maxWidth: .infinity)
                        } else {
                            LazyVStack(spacing: 12) {
                                ForEach(filteredRestaurants) { restaurant in
                                    NavigationLink(destination: RestaurantDetailView(restaurant: restaurant)) {
                                        RestaurantCardView(restaurant: restaurant)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal, 16)
                        }
                    }
                    .padding(.bottom, 24)
                }
            }
            .background(JagooTheme.background)
            .refreshable {
                await store.loadInitialData()
            }
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private var headerView: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                HStack(spacing: 0) {
                    Text("Jagoo")
                        .font(.system(size: 26, weight: .black, design: .rounded))
                        .foregroundColor(.white)
                    Text(".")
                        .font(.system(size: 26, weight: .black, design: .rounded))
                        .foregroundColor(JagooTheme.yellow)
                }
                Spacer()
                Button {
                    locationManager.requestLocation()
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: "mappin.and.ellipse")
                            .font(.caption)
                        Text(locationManager.addressText)
                            .font(.caption.weight(.semibold))
                            .lineLimit(1)
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(Color.white.opacity(0.18))
                    .clipShape(Capsule())
                }
            }

            Text(store.greetingText)
                .font(.subheadline.weight(.medium))
                .foregroundColor(.white.opacity(0.92))

            Button {
                store.selectedTab = 1
            } label: {
                HStack {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(.gray)
                    Text("Busca negocios o productos...")
                        .foregroundColor(.gray)
                        .font(.subheadline)
                    Spacer()
                    Image(systemName: "slider.horizontal.3")
                        .foregroundColor(.white)
                        .padding(8)
                        .background(JagooTheme.greenDark)
                        .clipShape(Circle())
                }
                .padding(.leading, 14)
                .padding(.trailing, 6)
                .padding(.vertical, 6)
                .background(Color.white)
                .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 14)
        .padding(.bottom, 18)
        .background(
            LinearGradient(
                colors: [JagooTheme.greenDark, JagooTheme.greenMid],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .clipShape(RoundedCornerShape(corners: [.bottomLeft, .bottomRight], radius: 24))
            .ignoresSafeArea(edges: .top)
        )
    }
}

struct RestaurantCardView: View {
    @EnvironmentObject var store: JagooStore
    let restaurant: Restaurant

    private var isFav: Bool {
        store.favoriteRestaurantIds.contains(restaurant.id)
    }

    var body: some View {
        HStack(spacing: 12) {
            AsyncImage(url: URL(string: restaurant.logoUrl.isEmpty ? restaurant.coverUrl : restaurant.logoUrl)) { phase in
                if let image = phase.image {
                    image.resizable().scaledToFill()
                } else {
                    JagooTheme.greenSoft
                        .overlay(Image(systemName: "storefront.fill").foregroundColor(JagooTheme.greenDark))
                }
            }
            .frame(width: 68, height: 68)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

            VStack(alignment: .leading, spacing: 4) {
                Text(restaurant.name)
                    .font(.subheadline.bold())
                    .foregroundColor(JagooTheme.textPrimary)
                    .lineLimit(1)
                Text(restaurant.category)
                    .font(.caption)
                    .foregroundColor(JagooTheme.textSecondary)
                    .lineLimit(1)
                HStack(spacing: 10) {
                    Label(String(format: "%.1f", restaurant.rating), systemImage: "star.fill")
                        .font(.caption2.bold())
                        .foregroundColor(.orange)
                    Text(restaurant.deliveryTime)
                        .font(.caption2)
                        .foregroundColor(JagooTheme.textSecondary)
                    Text(String(format: "Envío $%.2f", restaurant.deliveryFee))
                        .font(.caption2.weight(.semibold))
                        .foregroundColor(JagooTheme.greenDark)
                }
            }
            Spacer()
            Button {
                Task { await store.toggleFavorite(restaurantId: restaurant.id) }
            } label: {
                Image(systemName: isFav ? "heart.fill" : "heart")
                    .font(.subheadline)
                    .foregroundColor(isFav ? .red : .gray)
                    .padding(6)
            }
            .buttonStyle(.plain)
            Image(systemName: "chevron.right")
                .font(.caption.bold())
                .foregroundColor(.gray)
        }
        .padding(12)
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
        .shadow(color: .black.opacity(0.05), radius: 8, y: 2)
    }
}

struct RestaurantDetailView: View {
    @EnvironmentObject var store: JagooStore
    let restaurant: Restaurant

    private var dishes: [Dish] {
        store.allDishes.filter { $0.restaurantId == restaurant.id }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(restaurant.name)
                        .font(.title2.bold())
                        .foregroundColor(.white)
                    Text("\(restaurant.category) • \(restaurant.deliveryTime) • Envío $\(String(format: "%.2f", restaurant.deliveryFee))")
                        .font(.caption)
                        .foregroundColor(.white.opacity(0.9))
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(18)
                .background(JagooTheme.greenDark)

                if dishes.isEmpty {
                    Text("No hay productos disponibles en este momento.")
                        .font(.subheadline)
                        .foregroundColor(JagooTheme.textSecondary)
                        .padding(24)
                } else {
                    LazyVStack(spacing: 12) {
                        ForEach(dishes) { dish in
                            DishRowView(dish: dish)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                }
            }
        }
        .background(JagooTheme.background)
        .navigationTitle(restaurant.name)
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct DishRowView: View {
    @EnvironmentObject var store: JagooStore
    let dish: Dish

    var body: some View {
        let qty = store.quantity(for: dish.id)
        HStack(spacing: 12) {
            AsyncImage(url: URL(string: dish.imageUrl)) { phase in
                if let image = phase.image {
                    image.resizable().scaledToFill()
                } else {
                    JagooTheme.greenSoft
                        .overlay(Image(systemName: "bag.fill").foregroundColor(JagooTheme.greenDark))
                }
            }
            .frame(width: 68, height: 68)
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(dish.name)
                        .font(.subheadline.bold())
                        .foregroundColor(JagooTheme.textPrimary)
                        .lineLimit(2)
                    if dish.isAgeRestricted {
                        Text("+18")
                            .font(.caption2.bold())
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.red.opacity(0.14))
                            .foregroundColor(.red)
                            .clipShape(Capsule())
                    }
                }
                if !dish.description.isEmpty {
                    Text(dish.description)
                        .font(.caption)
                        .foregroundColor(JagooTheme.textSecondary)
                        .lineLimit(2)
                }
                Text(String(format: "$%.2f", dish.price))
                    .font(.subheadline.bold())
                    .foregroundColor(JagooTheme.greenDark)
            }

            Spacer()

            if qty == 0 {
                Button {
                    store.addToCart(dish)
                } label: {
                    Image(systemName: "plus")
                        .font(.subheadline.bold())
                        .foregroundColor(.white)
                        .frame(width: 34, height: 34)
                        .background(JagooTheme.greenDark)
                        .clipShape(Circle())
                }
            } else {
                HStack(spacing: 8) {
                    Button {
                        store.updateQuantity(dishId: dish.id, delta: -1)
                    } label: {
                        Image(systemName: "minus")
                            .font(.caption.bold())
                            .frame(width: 26, height: 26)
                            .background(Color.red.opacity(0.12))
                            .foregroundColor(.red)
                            .clipShape(Circle())
                    }
                    Text("\(qty)")
                        .font(.subheadline.bold())
                        .foregroundColor(JagooTheme.textPrimary)
                    Button {
                        store.updateQuantity(dishId: dish.id, delta: 1)
                    } label: {
                        Image(systemName: "plus")
                            .font(.caption.bold())
                            .frame(width: 26, height: 26)
                            .background(JagooTheme.greenDark)
                            .foregroundColor(.white)
                            .clipShape(Circle())
                    }
                }
            }
        }
        .padding(12)
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .shadow(color: .black.opacity(0.05), radius: 6, y: 2)
    }
}

struct RoundedCornerShape: Shape {
    var corners: UIRectCorner
    var radius: CGFloat

    func path(in rect: CGRect) -> Path {
        let path = UIBezierPath(
            roundedRect: rect,
            byRoundingCorners: corners,
            cornerRadii: CGSize(width: radius, height: radius)
        )
        return Path(path.cgPath)
    }
}
