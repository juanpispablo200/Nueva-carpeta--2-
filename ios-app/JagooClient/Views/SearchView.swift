import SwiftUI

struct SearchView: View {
    @EnvironmentObject var store: JagooStore
    @State private var query = ""
    @State private var selectedFilter = "Todos"

    private let filters = ["Todos", "Negocios", "Productos", "Mejor valorados", "Ofertas"]

    private var matchingRestaurants: [Restaurant] {
        let base = store.restaurants.filter { r in
            query.isEmpty || r.name.localizedCaseInsensitiveContains(query) || r.category.localizedCaseInsensitiveContains(query)
        }
        switch selectedFilter {
        case "Mejor valorados": return base.sorted { $0.rating > $1.rating }
        case "Ofertas": return base.filter { $0.isOffer }
        case "Productos": return []
        default: return base
        }
    }

    private var matchingDishes: [Dish] {
        guard selectedFilter != "Negocios" else { return [] }
        let base = store.allDishes.filter { d in
            query.isEmpty || d.name.localizedCaseInsensitiveContains(query) || d.restaurantName.localizedCaseInsensitiveContains(query)
        }
        if selectedFilter == "Ofertas" {
            return base.filter { $0.isOffer }
        }
        return Array(base.prefix(30))
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                VStack(spacing: 12) {
                    Text("Buscar")
                        .font(.title2.bold())
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)

                    HStack {
                        Image(systemName: "magnifyingglass").foregroundColor(.gray)
                        TextField("Busca negocios o productos...", text: $query)
                            .autocorrectionDisabled()
                        if !query.isEmpty {
                            Button { query = "" } label: {
                                Image(systemName: "xmark.circle.fill").foregroundColor(.gray)
                            }
                        }
                    }
                    .padding(11)
                    .background(Color.white)
                    .clipShape(Capsule())
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 14)
                .background(JagooTheme.greenDark.ignoresSafeArea(edges: .top))

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(filters, id: \.self) { chip in
                            let active = selectedFilter == chip
                            Button {
                                selectedFilter = chip
                            } label: {
                                Text(chip)
                                    .font(.caption.bold())
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(active ? JagooTheme.greenDark : Color.white)
                                    .foregroundColor(active ? .white : JagooTheme.textPrimary)
                                    .clipShape(Capsule())
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                }

                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 12) {
                        if !matchingRestaurants.isEmpty {
                            Text("Negocios (\(matchingRestaurants.count))")
                                .font(.subheadline.bold())
                                .foregroundColor(JagooTheme.textPrimary)
                            ForEach(matchingRestaurants) { r in
                                NavigationLink(destination: RestaurantDetailView(restaurant: r)) {
                                    RestaurantCardView(restaurant: r)
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        if !matchingDishes.isEmpty {
                            Text("Productos (\(matchingDishes.count))")
                                .font(.subheadline.bold())
                                .foregroundColor(JagooTheme.textPrimary)
                                .padding(.top, 6)
                            ForEach(matchingDishes) { dish in
                                DishRowView(dish: dish)
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 24)
                }
            }
            .background(JagooTheme.background)
            .toolbar(.hidden, for: .navigationBar)
        }
    }
}
