import SwiftUI

enum AppConfig {
    static let supabaseUrl: String = {
        if let value = Bundle.main.object(forInfoDictionaryKey: "SUPABASE_URL") as? String, !value.isEmpty {
            return value
        }
        return "https://tjgavwygdotetoatitju.supabase.co"
    }()

    static let supabaseAnonKey: String = {
        if let value = Bundle.main.object(forInfoDictionaryKey: "SUPABASE_ANON_KEY") as? String, !value.isEmpty {
            return value
        }
        return "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InRqZ2F2d3lnZG90ZXRvYXRpdGp1Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTQ4NjA2ODgsImV4cCI6MjExMDQzNjY4OH0.e_xgPLnPAgJgpUCRPcusITh9V2xVkn_O8B_AKs5PtaI"
    }()

    static let webBaseUrl = "https://jagoo-app.vercel.app"
    static let supportEmail = "jagoopedidos@gmail.com"
    static let bankName = "Banco del Pichincha"
    static let bankAccount = "Cuenta Ahorros: 220000000"
    static let bankHolder = "Jagoo S.A."
    static let bankRuc = "1790000000001"
    static let bankEmail = "jagoopedidos@gmail.com"
}

enum JagooTheme {
    static let greenDark = Color(red: 15/255, green: 81/255, blue: 50/255)      // #0F5132
    static let greenMid = Color(red: 19/255, green: 93/255, blue: 59/255)       // #135D3B
    static let greenSoft = Color(red: 235/255, green: 245/255, blue: 238/255)   // #EBF5EE
    static let yellow = Color(red: 255/255, green: 209/255, blue: 0/255)        // #FFD100
    static let background = Color(red: 245/255, green: 247/255, blue: 245/255)  // #F5F7F5
    static let textPrimary = Color(red: 20/255, green: 30/255, blue: 25/255)
    static let textSecondary = Color(red: 95/255, green: 108/255, blue: 101/255)
}
