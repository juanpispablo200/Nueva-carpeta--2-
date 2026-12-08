import Foundation
import CoreLocation
import Security

private enum KeychainSessionStore {
    private static let service = "com.jagoo.client.ios.auth"
    private static let account = "supabase_session_v1"

    static func save(_ data: Data) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
        var attrs = query
        attrs[kSecValueData as String] = data
        attrs[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        SecItemAdd(attrs as CFDictionary, nil)
    }

    static func load() -> Data? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        return status == errSecSuccess ? (result as? Data) : nil
    }

    static func delete() {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
    }
}

enum SupabaseError: LocalizedError {
    case invalidURL
    case serverError(String)
    case unauthorized

    var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "No se pudo conectar con el servidor."
        case .serverError(let msg):
            return msg
        case .unauthorized:
            return "Tu sesión expiró. Inicia sesión nuevamente."
        }
    }
}

final class SupabaseService {
    static let shared = SupabaseService()
    private let sessionKey = "jagoo_ios_auth_session_v1"

    private(set) var currentSession: AuthSession? {
        didSet {
            if let session = currentSession, let data = try? JSONEncoder().encode(session) {
                KeychainSessionStore.save(data)
                UserDefaults.standard.removeObject(forKey: sessionKey)
            } else {
                KeychainSessionStore.delete()
                UserDefaults.standard.removeObject(forKey: sessionKey)
            }
        }
    }

    private init() {
        if let data = KeychainSessionStore.load(),
           let saved = try? JSONDecoder().decode(AuthSession.self, from: data) {
            currentSession = saved
        } else if let legacy = UserDefaults.standard.data(forKey: sessionKey),
                  let saved = try? JSONDecoder().decode(AuthSession.self, from: legacy) {
            currentSession = saved
            KeychainSessionStore.save(legacy)
            UserDefaults.standard.removeObject(forKey: sessionKey)
        }
    }

    private func makeRequest(path: String, method: String = "GET", body: Data? = nil, contentType: String = "application/json") throws -> URLRequest {
        guard let url = URL(string: "\(AppConfig.supabaseUrl)\(path)") else {
            throw SupabaseError.invalidURL
        }
        var req = URLRequest(url: url)
        req.httpMethod = method
        req.timeoutInterval = 25
        req.setValue(AppConfig.supabaseAnonKey, forHTTPHeaderField: "apikey")
        req.setValue(contentType, forHTTPHeaderField: "Content-Type")
        if let token = currentSession?.accessToken {
            req.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        } else {
            req.setValue("Bearer \(AppConfig.supabaseAnonKey)", forHTTPHeaderField: "Authorization")
        }
        req.httpBody = body
        return req
    }

    private func perform(_ request: URLRequest, allowRetry: Bool = true) async throws -> Data {
        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw SupabaseError.serverError("Respuesta inválida del servidor.")
        }
        if http.statusCode == 401 {
            if allowRetry, await refreshSession() {
                var retried = request
                if let token = currentSession?.accessToken {
                    retried.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
                }
                return try await perform(retried, allowRetry: false)
            }
            throw SupabaseError.unauthorized
        }
        guard (200...299).contains(http.statusCode) else {
            let msg = extractErrorMessage(from: data) ?? "Error del servidor (\(http.statusCode))."
            throw SupabaseError.serverError(msg)
        }
        return data
    }

    private func refreshSession() async -> Bool {
        guard let refreshToken = currentSession?.refreshToken, !refreshToken.isEmpty else { return false }
        guard let body = try? JSONSerialization.data(withJSONObject: ["refresh_token": refreshToken]),
              let req = try? makeRequest(path: "/auth/v1/token?grant_type=refresh_token", method: "POST", body: body) else {
            return false
        }
        do {
            let data = try await perform(req, allowRetry: false)
            let refreshed = try JSONDecoder().decode(AuthSession.self, from: data)
            currentSession = refreshed
            return true
        } catch {
            return false
        }
    }

    private func extractErrorMessage(from data: Data) -> String? {
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return nil }
        return (json["msg"] as? String)
            ?? (json["error_description"] as? String)
            ?? (json["message"] as? String)
            ?? (json["error"] as? String)
    }

    // MARK: - Auth

    func signIn(email: String, password: String) async throws -> AuthSession {
        let payload: [String: String] = ["email": email.trimmingCharacters(in: .whitespacesAndNewlines), "password": password]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/auth/v1/token?grant_type=password", method: "POST", body: body)
        let data = try await perform(req)
        let session = try JSONDecoder().decode(AuthSession.self, from: data)
        currentSession = session
        return session
    }

    func signUp(email: String, password: String, fullName: String, phone: String) async throws -> AuthSession {
        let payload: [String: Any] = [
            "email": email.trimmingCharacters(in: .whitespacesAndNewlines),
            "password": password,
            "data": [
                "full_name": fullName,
                "phone": phone,
                "role": "customer"
            ]
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/auth/v1/signup", method: "POST", body: body)
        let data = try await perform(req)
        if let session = try? JSONDecoder().decode(AuthSession.self, from: data) {
            currentSession = session
            return session
        }
        return try await signIn(email: email, password: password)
    }

    func signOut() {
        currentSession = nil
    }

    func resetPassword(email: String) async throws {
        let payload = ["email": email.trimmingCharacters(in: .whitespacesAndNewlines)]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/auth/v1/recover", method: "POST", body: body)
        _ = try await perform(req, allowRetry: false)
    }

    func deleteAccount() async throws {
        let req = try makeRequest(path: "/functions/v1/delete-account", method: "POST", body: Data("{}".utf8))
        _ = try await perform(req)
        currentSession = nil
    }

    func fetchBankSettings() async throws -> [String: String] {
        let path = "/rest/v1/settings?key=in.(bank_name,bank_account_type,bank_account_number,bank_account_holder,bank_ruc)&select=key,value"
        let req = try makeRequest(path: path)
        let data = try await perform(req)
        struct SettingRow: Decodable { let key: String; let value: String }
        let rows = (try? JSONDecoder().decode([SettingRow].self, from: data)) ?? []
        var map: [String: String] = [:]
        for r in rows { map[r.key] = r.value }
        return map
    }

    func checkCoupon(code: String, orderTotal: Double) async throws -> Double {
        let payload: [String: Any] = [
            "p_code": code.trimmingCharacters(in: .whitespacesAndNewlines),
            "p_order_total": orderTotal
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/rest/v1/rpc/check_coupon", method: "POST", body: body)
        let data = try await perform(req)
        struct CouponRow: Decodable { let discount: Double? }
        if let list = try? JSONDecoder().decode([CouponRow].self, from: data), let first = list.first?.discount {
            return first
        }
        if let single = try? JSONDecoder().decode(CouponRow.self, from: data), let d = single.discount {
            return d
        }
        throw SupabaseError.serverError("Cupón no válido o expirado.")
    }

    // MARK: - Profile

    func fetchProfile(userId: String) async throws -> UserProfile? {
        let req = try makeRequest(path: "/rest/v1/profiles?id=eq.\(userId)&select=id,full_name,phone,role")
        let data = try await perform(req)
        return try JSONDecoder().decode([UserProfile].self, from: data).first
    }

    func updateProfile(userId: String, fullName: String, phone: String) async throws {
        let payload = ["full_name": fullName, "phone": phone]
        let body = try JSONSerialization.data(withJSONObject: payload)
        var req = try makeRequest(path: "/rest/v1/profiles?id=eq.\(userId)", method: "PATCH", body: body)
        req.setValue("return=minimal", forHTTPHeaderField: "Prefer")
        _ = try await perform(req)
    }

    // MARK: - Catalog

    func fetchRestaurants() async throws -> [Restaurant] {
        let req = try makeRequest(path: "/rest/v1/restaurants?is_active=eq.true&order=is_featured.desc,rating.desc")
        let data = try await perform(req)
        return try JSONDecoder().decode([Restaurant].self, from: data)
    }

    func fetchDishes(restaurantId: String? = nil) async throws -> [Dish] {
        let filter = restaurantId.map { "restaurant_id=eq.\($0)&" } ?? ""
        let req = try makeRequest(path: "/rest/v1/dishes?\(filter)is_available=eq.true&order=is_popular.desc,name.asc")
        let data = try await perform(req)
        return try JSONDecoder().decode([Dish].self, from: data)
    }

    func fetchPromotions() async throws -> [PromotionItem] {
        let req = try makeRequest(path: "/rest/v1/rpc/list_active_promotions", method: "POST", body: Data("{}".utf8))
        let data = try await perform(req)
        return (try? JSONDecoder().decode([PromotionItem].self, from: data)) ?? []
    }

    func fetchDeliveryZones() async throws -> [DeliveryZone] {
        let req = try makeRequest(path: "/rest/v1/delivery_zones?is_active=eq.true&order=sort_order.asc")
        let data = try await perform(req)
        return (try? JSONDecoder().decode([DeliveryZone].self, from: data)) ?? []
    }

    // MARK: - Orders

    func fetchOrders(customerId: String) async throws -> [OrderRecord] {
        let req = try makeRequest(path: "/rest/v1/orders?customer_id=eq.\(customerId)&order=created_at.desc&limit=30")
        let data = try await perform(req)
        return try JSONDecoder().decode([OrderRecord].self, from: data)
    }

    func createOrder(
        restaurantId: String,
        items: [CartItem],
        deliveryAddress: String,
        zoneId: String?,
        paymentMethod: String,
        cashTendered: Double?,
        couponCode: String? = nil,
        prescriptionPath: String? = nil,
        ageConfirmed: Bool,
        deliveryLat: Double? = nil,
        deliveryLng: Double? = nil,
        deliveryReference: String? = nil
    ) async throws -> CreateOrderResponse {
        let itemsPayload: [[String: Any]] = items.map { item in
            [
                "dish_id": item.dish.id,
                "quantity": item.quantity,
                "unit_price": item.dish.price,
                "special_instructions": "",
                "selected_options_json": []
            ]
        }
        var params: [String: Any] = [
            "p_restaurant_id": restaurantId,
            "p_items": itemsPayload,
            "p_delivery_address": deliveryAddress,
            "p_payment_method": paymentMethod,
            "p_age_confirmed": ageConfirmed
        ]
        if let zoneId { params["p_zone_id"] = zoneId }
        if let cashTendered { params["p_cash_tendered"] = cashTendered }
        if let couponCode, !couponCode.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            params["p_coupon_code"] = couponCode.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        if let prescriptionPath, !prescriptionPath.isEmpty {
            params["p_prescription_path"] = prescriptionPath
        }
        if let deliveryLat { params["p_delivery_lat"] = deliveryLat }
        if let deliveryLng { params["p_delivery_lng"] = deliveryLng }
        if let deliveryReference, !deliveryReference.isEmpty {
            params["p_delivery_reference"] = deliveryReference
        }

        let body = try JSONSerialization.data(withJSONObject: params)
        let req = try makeRequest(path: "/rest/v1/rpc/create_order", method: "POST", body: body)
        let data = try await perform(req)
        return try JSONDecoder().decode(CreateOrderResponse.self, from: data)
    }

    func calculateDistanceDeliveryFee(
        restaurantId: String,
        lat: Double,
        lng: Double
    ) async throws -> (distanceKm: Double, deliveryFee: Double) {
        let params: [String: Any] = [
            "p_restaurant_id": restaurantId,
            "p_delivery_lat": lat,
            "p_delivery_lng": lng
        ]
        let body = try JSONSerialization.data(withJSONObject: params)
        let req = try makeRequest(path: "/rest/v1/rpc/calculate_distance_delivery_fee", method: "POST", body: body)
        let data = try await perform(req)
        let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
        let km = (json["distance_km"] as? Double) ?? 0
        let fee = (json["delivery_fee"] as? Double) ?? 1.50
        return (km, fee)
    }

    func uploadCustomerIdPhoto(imageData: Data) async throws -> String {
        guard let uid = currentSession?.user.id else { throw SupabaseError.unauthorized }
        let filePath = "\(uid)/cedula.jpg"
        var uploadReq = try makeRequest(
            path: "/storage/v1/object/customer-id-verifications/\(filePath)",
            method: "POST",
            body: imageData,
            contentType: "image/jpeg"
        )
        uploadReq.setValue("true", forHTTPHeaderField: "x-upsert")
        _ = try await perform(uploadReq)
        return filePath
    }

    func submitCustomerAgeVerification(
        cedula: String,
        birthDateIso: String,
        photoPath: String,
        consentAccepted: Bool
    ) async throws -> Bool {
        let params: [String: Any] = [
            "p_cedula": cedula,
            "p_birth_date": birthDateIso,
            "p_photo_path": photoPath,
            "p_consent_accepted": consentAccepted
        ]
        let body = try JSONSerialization.data(withJSONObject: params)
        let req = try makeRequest(path: "/rest/v1/rpc/submit_customer_age_verification", method: "POST", body: body)
        let data = try await perform(req)
        let json = (try? JSONSerialization.jsonObject(with: data) as? [String: Any]) ?? [:]
        return (json["is_adult"] as? Bool) ?? false
    }

    func uploadPrescription(imageData: Data) async throws -> String {
        guard let uid = currentSession?.user.id else { throw SupabaseError.unauthorized }
        let filePath = "\(uid)/rx_\(Int(Date().timeIntervalSince1970)).jpg"
        let uploadReq = try makeRequest(
            path: "/storage/v1/object/prescriptions/\(filePath)",
            method: "POST",
            body: imageData,
            contentType: "image/jpeg"
        )
        _ = try await perform(uploadReq)
        return filePath
    }

    // MARK: - Push Tokens, Addresses, Favorites, Live Tracking & Ratings

    func registerDeviceToken(token: String, platform: String = "ios") async throws {
        guard let uid = currentSession?.user.id else { throw SupabaseError.unauthorized }
        let payload: [String: Any] = [
            "user_id": uid,
            "token": token,
            "platform": platform
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        var req = try makeRequest(path: "/rest/v1/device_tokens", method: "POST", body: body)
        req.setValue("resolution=merge-duplicates,return=minimal", forHTTPHeaderField: "Prefer")
        _ = try await perform(req)
    }

    func fetchAddresses(userId: String) async throws -> [SavedAddress] {
        let req = try makeRequest(path: "/rest/v1/addresses?user_id=eq.\(userId)&order=is_primary.desc,created_at.desc")
        let data = try await perform(req)
        return (try? JSONDecoder().decode([SavedAddress].self, from: data)) ?? []
    }

    func addAddress(userId: String, label: String, fullAddress: String) async throws {
        let payload: [String: Any] = [
            "user_id": userId,
            "label": label.trimmingCharacters(in: .whitespacesAndNewlines),
            "full_address": fullAddress.trimmingCharacters(in: .whitespacesAndNewlines),
            "is_primary": false
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        var req = try makeRequest(path: "/rest/v1/addresses", method: "POST", body: body)
        req.setValue("return=minimal", forHTTPHeaderField: "Prefer")
        _ = try await perform(req)
    }

    func deleteAddress(id: String) async throws {
        var req = try makeRequest(path: "/rest/v1/addresses?id=eq.\(id)", method: "DELETE")
        req.setValue("return=minimal", forHTTPHeaderField: "Prefer")
        _ = try await perform(req)
    }

    func fetchFavoriteIds(userId: String) async throws -> Set<String> {
        let req = try makeRequest(path: "/rest/v1/favorites?user_id=eq.\(userId)&select=restaurant_id")
        let data = try await perform(req)
        struct FavRow: Decodable { let restaurant_id: String }
        let rows = (try? JSONDecoder().decode([FavRow].self, from: data)) ?? []
        return Set(rows.map { $0.restaurant_id })
    }

    func toggleFavorite(restaurantId: String) async throws {
        let body = try JSONSerialization.data(withJSONObject: ["p_restaurant_id": restaurantId])
        let req = try makeRequest(path: "/rest/v1/rpc/toggle_favorite", method: "POST", body: body)
        _ = try await perform(req)
    }

    func fetchDriverLocation(orderId: String) async throws -> DriverLocationPoint? {
        let body = try JSONSerialization.data(withJSONObject: ["p_order_id": orderId])
        let req = try makeRequest(path: "/rest/v1/rpc/get_driver_location", method: "POST", body: body)
        let data = try await perform(req)
        if let list = try? JSONDecoder().decode([DriverLocationPoint].self, from: data), let first = list.first {
            return first
        }
        return try? JSONDecoder().decode(DriverLocationPoint.self, from: data)
    }

    func submitRating(orderId: String, restaurantStars: Int, courierStars: Int, comment: String) async throws {
        let payload: [String: Any] = [
            "p_order_id": orderId,
            "p_restaurant_stars": restaurantStars,
            "p_courier_stars": courierStars,
            "p_restaurant_comment": comment.trimmingCharacters(in: .whitespacesAndNewlines),
            "p_courier_comment": ""
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/rest/v1/rpc/submit_rating", method: "POST", body: body)
        _ = try await perform(req)
    }

    func uploadPaymentProofImage(imageData: Data) async throws -> String {
        guard let uid = currentSession?.user.id else { throw SupabaseError.unauthorized }
        let filePath = "\(uid)/transfer_\(Int(Date().timeIntervalSince1970))_\(UUID().uuidString.prefix(6)).jpg"
        let uploadReq = try makeRequest(
            path: "/storage/v1/object/payment-proofs/\(filePath)",
            method: "POST",
            body: imageData,
            contentType: "image/jpeg"
        )
        _ = try await perform(uploadReq)
        return filePath
    }

    func attachPaymentProof(orderId: String, filePath: String, amount: Double) async throws {
        let rpcPayload: [String: Any] = [
            "p_order_id": orderId,
            "p_image_url": filePath,
            "p_reference_number": NSNull(),
            "p_amount": amount
        ]
        let rpcBody = try JSONSerialization.data(withJSONObject: rpcPayload)
        let rpcReq = try makeRequest(path: "/rest/v1/rpc/upload_payment_proof", method: "POST", body: rpcBody)
        _ = try await perform(rpcReq)
    }

    func linkTransferGroup(orderIds: [String], groupId: String) async throws {
        let payload: [String: Any] = [
            "p_order_ids": orderIds,
            "p_transfer_group_id": groupId
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let req = try makeRequest(path: "/rest/v1/rpc/link_transfer_group", method: "POST", body: body)
        _ = try await perform(req)
    }

    func uploadPaymentProof(orderId: String, imageData: Data, amount: Double) async throws {
        let filePath = try await uploadPaymentProofImage(imageData: imageData)
        try await attachPaymentProof(orderId: orderId, filePath: filePath, amount: amount)
    }
}

final class LocationManager: NSObject, ObservableObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    @Published var addressText: String = "Ubicación actual (GPS)"
    @Published var lastLocation: CLLocation? = nil

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    func requestLocation() {
        manager.requestWhenInUseAuthorization()
        manager.requestLocation()
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.first else { return }
        DispatchQueue.main.async { [weak self] in
            self?.lastLocation = location
        }
        CLGeocoder().reverseGeocodeLocation(location) { [weak self] placemarks, _ in
            guard let place = placemarks?.first else { return }
            let parts = [place.thoroughfare, place.subLocality, place.locality]
                .compactMap { $0 }
                .filter { !$0.isEmpty }
            if !parts.isEmpty {
                DispatchQueue.main.async {
                    self?.addressText = parts.joined(separator: ", ")
                }
            }
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        // Conserva la dirección actual si el usuario niega GPS o no hay señal
    }
}
