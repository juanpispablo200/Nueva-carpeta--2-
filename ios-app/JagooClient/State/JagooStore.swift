import Foundation
import SwiftUI

@MainActor
final class JagooStore: ObservableObject {
    @Published var isAuthenticated: Bool = false
    @Published var profile: UserProfile = UserProfile()
    @Published var userEmail: String = ""

    @Published var restaurants: [Restaurant] = []
    @Published var allDishes: [Dish] = []
    @Published var promotions: [PromotionItem] = []
    @Published var zones: [DeliveryZone] = []
    @Published var orders: [OrderRecord] = []
    @Published var bankSettings: [String: String] = [:]
    @Published var addresses: [SavedAddress] = []
    @Published var favoriteRestaurantIds: Set<String> = []
    @Published var selectedZoneId: String?

    @Published var cartItems: [CartItem] = [] {
        didSet { persistCart() }
    }
    @Published var deliveryAddress: String = ""
    @Published var selectedTab: Int = 0

    @Published var isLoadingCatalog: Bool = false
    @Published var isPlacingOrder: Bool = false
    @Published var errorMessage: String?

    private let cartStorageKey = "jagoo_ios_cart_items_v1"
    private let avatarStorageKey = "jagoo_ios_avatar_data_v1"
    @Published var avatarData: Data?

    init() {
        loadPersistedCart()
        avatarData = UserDefaults.standard.data(forKey: avatarStorageKey)
        if let session = SupabaseService.shared.currentSession {
            isAuthenticated = true
            userEmail = session.user.email ?? ""
            Task { await loadInitialData() }
        }
    }

    var firstName: String {
        let trimmed = profile.fullName.trimmingCharacters(in: .whitespacesAndNewlines)
        if let first = trimmed.split(separator: " ").first {
            return String(first)
        }
        return "bienvenido"
    }

    var greetingText: String {
        let hour = Calendar.current.component(.hour, from: Date())
        let base: String
        switch hour {
        case 5..<12: base = "Buenos días"
        case 12..<19: base = "Buenas tardes"
        default: base = "Buenas noches"
        }
        return "\(base), \(firstName)"
    }

    var cartCount: Int {
        cartItems.reduce(0) { $0 + $1.quantity }
    }

    var cartSubtotal: Double {
        cartItems.reduce(0) { $0 + $1.totalPrice }
    }

    var cartDeliveryFee: Double {
        guard let firstStoreId = cartItems.first?.restaurantId else { return 0 }
        if let zid = selectedZoneId, let zone = zones.first(where: { $0.id == zid }) {
            return zone.fee
        }
        if let zone = zones.first { return zone.fee }
        return restaurants.first(where: { $0.id == firstStoreId })?.deliveryFee ?? 1.50
    }

    var cartTotal: Double {
        cartSubtotal + cartDeliveryFee
    }

    var cartHasAgeRestricted: Bool {
        cartItems.contains { $0.dish.isAgeRestricted }
    }

    var cartRequiresPrescription: Bool {
        cartItems.contains { $0.dish.requiresPrescription }
    }

    var activeOrder: OrderRecord? {
        orders.first(where: { $0.isActiveOrder })
    }

    var profileCompletionPercent: Int {
        var score = 20
        if !profile.fullName.trimmingCharacters(in: .whitespaces).isEmpty { score += 30 }
        if !profile.phone.trimmingCharacters(in: .whitespaces).isEmpty { score += 25 }
        if avatarData != nil { score += 25 }
        return min(score, 100)
    }

    // MARK: - Auth

    func signIn(email: String, password: String) async {
        errorMessage = nil
        do {
            let session = try await SupabaseService.shared.signIn(email: email, password: password)
            userEmail = session.user.email ?? email
            isAuthenticated = true
            await loadInitialData()
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func signUp(email: String, password: String, fullName: String, phone: String) async {
        errorMessage = nil
        do {
            let session = try await SupabaseService.shared.signUp(email: email, password: password, fullName: fullName, phone: phone)
            userEmail = session.user.email ?? email
            isAuthenticated = true
            await loadInitialData()
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func signOut() {
        SupabaseService.shared.signOut()
        isAuthenticated = false
        orders = []
        profile = UserProfile()
        selectedTab = 0
    }

    func resetPassword(email: String) async -> String? {
        do {
            try await SupabaseService.shared.resetPassword(email: email)
            return nil
        } catch {
            return error.localizedDescription
        }
    }

    func deleteAccount() async -> Bool {
        errorMessage = nil
        do {
            try await SupabaseService.shared.deleteAccount()
            isAuthenticated = false
            orders = []
            cartItems = []
            profile = UserProfile()
            selectedTab = 0
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func validateCoupon(code: String) async -> (discount: Double, error: String?) {
        do {
            let discount = try await SupabaseService.shared.checkCoupon(code: code, orderTotal: cartTotal)
            return (discount, nil)
        } catch {
            return (0, error.localizedDescription)
        }
    }

    // MARK: - Data

    func loadInitialData() async {
        isLoadingCatalog = true
        defer { isLoadingCatalog = false }

        async let fetchedRestaurants = try? SupabaseService.shared.fetchRestaurants()
        async let fetchedDishes = try? SupabaseService.shared.fetchDishes()
        async let fetchedPromos = try? SupabaseService.shared.fetchPromotions()
        async let fetchedZones = try? SupabaseService.shared.fetchDeliveryZones()
        async let fetchedBank = try? SupabaseService.shared.fetchBankSettings()

        restaurants = (await fetchedRestaurants) ?? []
        allDishes = (await fetchedDishes) ?? []
        promotions = (await fetchedPromos) ?? []
        zones = (await fetchedZones) ?? []
        if selectedZoneId == nil { selectedZoneId = zones.first?.id }
        bankSettings = (await fetchedBank) ?? [:]

        if let uid = SupabaseService.shared.currentSession?.user.id {
            if let p = try? await SupabaseService.shared.fetchProfile(userId: uid) {
                if p.role != "customer" {
                    signOut()
                    errorMessage = "Esta aplicación es exclusiva para clientes Jagoo."
                    return
                }
                profile = p
            }
            async let fetchedOrders = try? SupabaseService.shared.fetchOrders(customerId: uid)
            async let fetchedAddresses = try? SupabaseService.shared.fetchAddresses(userId: uid)
            async let fetchedFavs = try? SupabaseService.shared.fetchFavoriteIds(userId: uid)

            orders = (await fetchedOrders) ?? []
            addresses = (await fetchedAddresses) ?? []
            favoriteRestaurantIds = (await fetchedFavs) ?? []
            await PushNotificationManager.shared.syncTokenToSupabase()
        }
    }

    func toggleFavorite(restaurantId: String) async {
        let wasFav = favoriteRestaurantIds.contains(restaurantId)
        if wasFav {
            favoriteRestaurantIds.remove(restaurantId)
        } else {
            favoriteRestaurantIds.insert(restaurantId)
        }
        do {
            try await SupabaseService.shared.toggleFavorite(restaurantId: restaurantId)
        } catch {
            if wasFav {
                favoriteRestaurantIds.insert(restaurantId)
            } else {
                favoriteRestaurantIds.remove(restaurantId)
            }
        }
    }

    func addAddress(label: String, fullAddress: String) async -> Bool {
        guard let uid = SupabaseService.shared.currentSession?.user.id else { return false }
        do {
            try await SupabaseService.shared.addAddress(userId: uid, label: label, fullAddress: fullAddress)
            addresses = (try? await SupabaseService.shared.fetchAddresses(userId: uid)) ?? addresses
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func deleteAddress(id: String) async {
        do {
            try await SupabaseService.shared.deleteAddress(id: id)
            addresses.removeAll { $0.id == id }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func fetchDriverLocation(orderId: String) async -> DriverLocationPoint? {
        try? await SupabaseService.shared.fetchDriverLocation(orderId: orderId)
    }

    func submitOrderRating(orderId: String, restaurantStars: Int, courierStars: Int, comment: String) async -> Bool {
        do {
            try await SupabaseService.shared.submitRating(
                orderId: orderId,
                restaurantStars: restaurantStars,
                courierStars: courierStars,
                comment: comment
            )
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func refreshOrders() async {
        guard let uid = SupabaseService.shared.currentSession?.user.id else { return }
        if let o = try? await SupabaseService.shared.fetchOrders(customerId: uid) {
            orders = o
        }
    }

    func saveProfile(fullName: String, phone: String) async -> Bool {
        guard let uid = SupabaseService.shared.currentSession?.user.id else { return false }
        do {
            try await SupabaseService.shared.updateProfile(userId: uid, fullName: fullName, phone: phone)
            profile.fullName = fullName
            profile.phone = phone
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func saveAvatar(_ data: Data) {
        avatarData = data
        UserDefaults.standard.set(data, forKey: avatarStorageKey)
    }

    // MARK: - Cart (Persisted in UserDefaults)

    func addToCart(_ dish: Dish) {
        if let idx = cartItems.firstIndex(where: { $0.dish.id == dish.id }) {
            cartItems[idx].quantity += 1
        } else {
            cartItems.append(
                CartItem(
                    dish: dish,
                    restaurantId: dish.restaurantId,
                    restaurantName: dish.restaurantName,
                    quantity: 1
                )
            )
        }
    }

    func updateQuantity(dishId: String, delta: Int) {
        guard let idx = cartItems.firstIndex(where: { $0.dish.id == dishId }) else { return }
        let next = cartItems[idx].quantity + delta
        if next <= 0 {
            cartItems.remove(at: idx)
        } else {
            cartItems[idx].quantity = next
        }
    }

    func quantity(for dishId: String) -> Int {
        cartItems.first(where: { $0.dish.id == dishId })?.quantity ?? 0
    }

    private func persistCart() {
        if let data = try? JSONEncoder().encode(cartItems) {
            UserDefaults.standard.set(data, forKey: cartStorageKey)
        }
    }

    private func loadPersistedCart() {
        if let data = UserDefaults.standard.data(forKey: cartStorageKey),
           let decoded = try? JSONDecoder().decode([CartItem].self, from: data) {
            cartItems = decoded
        }
    }

    // MARK: - Checkout

    func placeOrder(
        paymentMethod: String,
        address: String,
        transferProofData: Data?,
        prescriptionData: Data? = nil,
        couponCode: String? = nil,
        zoneId: String? = nil,
        ageConfirmed: Bool,
        deliveryLat: Double? = nil,
        deliveryLng: Double? = nil,
        idPhotoData: Data? = nil,
        cedula: String? = nil,
        birthDateIso: String? = nil,
        ageConsentAccepted: Bool = false
    ) async -> Bool {
        guard !cartItems.isEmpty else { return false }
        isPlacingOrder = true
        errorMessage = nil
        defer { isPlacingOrder = false }

        do {
            // Si el pedido requiere verificación +18 y el usuario adjuntó foto de cédula, subirla al bucket privado primero
            if let idPhoto = idPhotoData, let ced = cedula, let birth = birthDateIso, ageConsentAccepted {
                let photoPath = try await SupabaseService.shared.uploadCustomerIdPhoto(imageData: idPhoto)
                let isAdult = try await SupabaseService.shared.submitCustomerAgeVerification(
                    cedula: ced,
                    birthDateIso: birth,
                    photoPath: photoPath,
                    consentAccepted: true
                )
                if !isAdult {
                    errorMessage = "La venta de bebidas alcohólicas está prohibida para menores de 18 años."
                    return false
                }
            }

            var uploadedPrescriptionPath: String? = nil
            if let rxData = prescriptionData {
                uploadedPrescriptionPath = try await SupabaseService.shared.uploadPrescription(imageData: rxData)
            }
            let effectiveZoneId = zoneId ?? selectedZoneId ?? zones.first?.id
            let grouped = Dictionary(grouping: cartItems, by: { $0.restaurantId })
            var appliedCoupon = false
            var uploadedProofPath: String? = nil
            if paymentMethod == "transfer", let proof = transferProofData {
                uploadedProofPath = try await SupabaseService.shared.uploadPaymentProofImage(imageData: proof)
            }
            var createdOrderIds: [String] = []
            for (storeId, items) in grouped {
                let subtotal = items.reduce(0) { $0 + $1.totalPrice }
                let fee = zones.first(where: { $0.id == effectiveZoneId })?.fee
                    ?? restaurants.first(where: { $0.id == storeId })?.deliveryFee
                    ?? cartDeliveryFee
                let codeForThisOrder = appliedCoupon ? nil : couponCode
                let res = try await SupabaseService.shared.createOrder(
                    restaurantId: storeId,
                    items: items,
                    deliveryAddress: address.isEmpty ? "Ubicación actual (GPS)" : address,
                    zoneId: effectiveZoneId,
                    paymentMethod: paymentMethod,
                    cashTendered: paymentMethod == "cash" ? (subtotal + fee) : nil,
                    couponCode: codeForThisOrder,
                    prescriptionPath: uploadedPrescriptionPath,
                    ageConfirmed: ageConfirmed,
                    deliveryLat: deliveryLat,
                    deliveryLng: deliveryLng
                )
                createdOrderIds.append(res.orderId)
                if codeForThisOrder != nil { appliedCoupon = true }
                if paymentMethod == "transfer", let sharedPath = uploadedProofPath {
                    try await SupabaseService.shared.attachPaymentProof(
                        orderId: res.orderId,
                        filePath: sharedPath,
                        amount: res.total
                    )
                }
            }
            if paymentMethod == "transfer", createdOrderIds.count > 1 {
                try? await SupabaseService.shared.linkTransferGroup(
                    orderIds: createdOrderIds,
                    groupId: UUID().uuidString.lowercased()
                )
            }
            cartItems = []
            await refreshOrders()
            selectedTab = 2 // Ir directo a Pedidos
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }
}
