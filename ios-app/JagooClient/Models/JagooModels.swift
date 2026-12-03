import Foundation

struct AuthSession: Codable {
    let accessToken: String
    let refreshToken: String
    let user: AuthUser

    enum CodingKeys: String, CodingKey {
        case accessToken = "access_token"
        case refreshToken = "refresh_token"
        case user
    }
}

struct AuthUser: Codable {
    let id: String
    let email: String?
}

struct UserProfile: Codable, Identifiable {
    let id: String
    var fullName: String
    var phone: String
    var role: String

    enum CodingKeys: String, CodingKey {
        case id
        case fullName = "full_name"
        case phone
        case role
    }

    init(id: String = "", fullName: String = "", phone: String = "", role: String = "customer") {
        self.id = id
        self.fullName = fullName
        self.phone = phone
        self.role = role
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? ""
        fullName = (try? c.decode(String.self, forKey: .fullName)) ?? ""
        phone = (try? c.decode(String.self, forKey: .phone)) ?? ""
        role = (try? c.decode(String.self, forKey: .role)) ?? "customer"
    }
}

struct Restaurant: Codable, Identifiable, Hashable {
    let id: String
    let name: String
    let category: String
    let description: String
    let logoUrl: String
    let coverUrl: String
    let rating: Double
    let reviewCount: Int
    let deliveryTime: String
    let deliveryFee: Double
    let minOrder: Double
    let isOpen: Bool
    let isFeatured: Bool
    let isOffer: Bool
    let offerText: String?
    let businessType: String
    let isActive: Bool

    enum CodingKeys: String, CodingKey {
        case id, name, category, description, rating
        case logoUrl = "logo_url"
        case coverUrl = "cover_url"
        case reviewCount = "review_count"
        case deliveryTime = "delivery_time"
        case deliveryFee = "delivery_fee"
        case minOrder = "min_order"
        case isOpen = "is_open"
        case isFeatured = "is_featured"
        case isOffer = "is_offer"
        case offerText = "offer_text"
        case businessType = "business_type"
        case isActive = "is_active"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        name = (try? c.decode(String.self, forKey: .name)) ?? "Negocio"
        category = (try? c.decode(String.self, forKey: .category)) ?? ""
        description = (try? c.decode(String.self, forKey: .description)) ?? ""
        logoUrl = (try? c.decode(String.self, forKey: .logoUrl)) ?? ""
        coverUrl = (try? c.decode(String.self, forKey: .coverUrl)) ?? ""
        rating = (try? c.decode(Double.self, forKey: .rating)) ?? 4.8
        reviewCount = (try? c.decode(Int.self, forKey: .reviewCount)) ?? 0
        deliveryTime = (try? c.decode(String.self, forKey: .deliveryTime)) ?? "25-35 min"
        deliveryFee = (try? c.decode(Double.self, forKey: .deliveryFee)) ?? 1.50
        minOrder = (try? c.decode(Double.self, forKey: .minOrder)) ?? 5.00
        isOpen = (try? c.decode(Bool.self, forKey: .isOpen)) ?? true
        isFeatured = (try? c.decode(Bool.self, forKey: .isFeatured)) ?? false
        isOffer = (try? c.decode(Bool.self, forKey: .isOffer)) ?? false
        offerText = try? c.decode(String.self, forKey: .offerText)
        businessType = (try? c.decode(String.self, forKey: .businessType)) ?? "restaurante"
        isActive = (try? c.decode(Bool.self, forKey: .isActive)) ?? true
    }
}

struct Dish: Codable, Identifiable, Hashable {
    let id: String
    let restaurantId: String
    let restaurantName: String
    let sectionName: String
    let name: String
    let description: String
    let price: Double
    let imageUrl: String
    let isAvailable: Bool
    let isPopular: Bool
    let isOffer: Bool
    let offerBadge: String?
    let isAgeRestricted: Bool
    let requiresPrescription: Bool

    enum CodingKeys: String, CodingKey {
        case id, name, description, price
        case restaurantId = "restaurant_id"
        case restaurantName = "restaurant_name"
        case sectionName = "section_name"
        case imageUrl = "image_url"
        case isAvailable = "is_available"
        case isPopular = "is_popular"
        case isOffer = "is_offer"
        case offerBadge = "offer_badge"
        case isAgeRestricted = "is_age_restricted"
        case requiresPrescription = "requires_prescription"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        restaurantId = (try? c.decode(String.self, forKey: .restaurantId)) ?? ""
        restaurantName = (try? c.decode(String.self, forKey: .restaurantName)) ?? ""
        sectionName = (try? c.decode(String.self, forKey: .sectionName)) ?? "General"
        name = (try? c.decode(String.self, forKey: .name)) ?? "Producto"
        description = (try? c.decode(String.self, forKey: .description)) ?? ""
        price = (try? c.decode(Double.self, forKey: .price)) ?? 0.0
        imageUrl = (try? c.decode(String.self, forKey: .imageUrl)) ?? ""
        isAvailable = (try? c.decode(Bool.self, forKey: .isAvailable)) ?? true
        isPopular = (try? c.decode(Bool.self, forKey: .isPopular)) ?? false
        isOffer = (try? c.decode(Bool.self, forKey: .isOffer)) ?? false
        offerBadge = try? c.decode(String.self, forKey: .offerBadge)
        isAgeRestricted = (try? c.decode(Bool.self, forKey: .isAgeRestricted)) ?? false
        requiresPrescription = (try? c.decode(Bool.self, forKey: .requiresPrescription)) ?? false
    }
}

struct CartItem: Codable, Identifiable, Equatable {
    var id: String { dish.id }
    let dish: Dish
    let restaurantId: String
    let restaurantName: String
    var quantity: Int

    var totalPrice: Double {
        dish.price * Double(quantity)
    }
}

struct DeliveryZone: Codable, Identifiable {
    let id: String
    let name: String
    let fee: Double
    let isActive: Bool
    let sortOrder: Int

    enum CodingKeys: String, CodingKey {
        case id, name, fee
        case isActive = "is_active"
        case sortOrder = "sort_order"
    }
}

struct OrderRecord: Codable, Identifiable {
    let id: String
    let restaurantId: String
    let restaurantName: String
    let restaurantLogoUrl: String
    let subtotal: Double
    let deliveryFee: Double
    let total: Double
    let status: String
    let deliveryAddress: String?
    let paymentMethod: String?
    let paymentStatus: String?
    let createdAt: String

    enum CodingKeys: String, CodingKey {
        case id, subtotal, total, status
        case restaurantId = "restaurant_id"
        case restaurantName = "restaurant_name"
        case restaurantLogoUrl = "restaurant_logo_url"
        case deliveryFee = "delivery_fee"
        case deliveryAddress = "delivery_address"
        case paymentMethod = "payment_method"
        case paymentStatus = "payment_status"
        case createdAt = "created_at"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        restaurantId = (try? c.decode(String.self, forKey: .restaurantId)) ?? ""
        restaurantName = (try? c.decode(String.self, forKey: .restaurantName)) ?? "Negocio"
        restaurantLogoUrl = (try? c.decode(String.self, forKey: .restaurantLogoUrl)) ?? ""
        subtotal = (try? c.decode(Double.self, forKey: .subtotal)) ?? 0
        deliveryFee = (try? c.decode(Double.self, forKey: .deliveryFee)) ?? 0
        total = (try? c.decode(Double.self, forKey: .total)) ?? 0
        status = (try? c.decode(String.self, forKey: .status)) ?? "pending"
        deliveryAddress = try? c.decode(String.self, forKey: .deliveryAddress)
        paymentMethod = try? c.decode(String.self, forKey: .paymentMethod)
        paymentStatus = try? c.decode(String.self, forKey: .paymentStatus)
        createdAt = (try? c.decode(String.self, forKey: .createdAt)) ?? ""
    }

    var shortCode: String {
        "JG-\(id.prefix(6).uppercased())"
    }

    var isActiveOrder: Bool {
        !["delivered", "cancelled", "rejected"].contains(status.lowercased())
    }
}

struct CreateOrderResponse: Codable {
    let orderId: String
    let subtotal: Double
    let deliveryFee: Double
    let discount: Double
    let total: Double

    enum CodingKeys: String, CodingKey {
        case orderId = "order_id"
        case subtotal
        case deliveryFee = "delivery_fee"
        case discount
        case total
    }
}

struct PromotionItem: Codable, Identifiable {
    let id: String
    let restaurantId: String
    let restaurantName: String
    let title: String
    let discountPercent: Int

    enum CodingKeys: String, CodingKey {
        case id, title
        case restaurantId = "restaurant_id"
        case restaurantName = "restaurant_name"
        case discountPercent = "discount_percent"
    }
}

struct SavedAddress: Codable, Identifiable, Equatable {
    let id: String
    let label: String
    let fullAddress: String
    let isPrimary: Bool

    enum CodingKeys: String, CodingKey {
        case id, label
        case fullAddress = "full_address"
        case isPrimary = "is_primary"
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? c.decode(String.self, forKey: .id)) ?? UUID().uuidString
        label = (try? c.decode(String.self, forKey: .label)) ?? "Casa"
        fullAddress = (try? c.decode(String.self, forKey: .fullAddress)) ?? ""
        isPrimary = (try? c.decode(Bool.self, forKey: .isPrimary)) ?? false
    }
}

struct DriverLocationPoint: Codable, Identifiable, Equatable {
    var id: String { "\(lat),\(lng)" }
    let lat: Double
    let lng: Double
    let updatedAt: String?

    enum CodingKeys: String, CodingKey {
        case lat, lng
        case updatedAt = "updated_at"
    }
}

enum EcuadorCedulaValidator {
    static func isValid(_ raw: String) -> Bool {
        let digits = raw.filter { $0.isNumber }
        guard digits.count == 10 else { return false }
        let nums = digits.compactMap { Int(String($0)) }
        guard nums.count == 10 else { return false }

        let province = nums[0] * 10 + nums[1]
        guard (1...24).contains(province) || province == 30 else { return false }
        guard nums[2] < 6 else { return false }

        let coeffs = [2, 1, 2, 1, 2, 1, 2, 1, 2]
        var sum = 0
        for i in 0..<9 {
            var v = nums[i] * coeffs[i]
            if v >= 10 { v -= 9 }
            sum += v
        }
        let checkDigit = (10 - (sum % 10)) % 10
        return checkDigit == nums[9]
    }
}
