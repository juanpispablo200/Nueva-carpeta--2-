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
    static let bankName = "Deuna - Banco Pichincha"
    static let bankAccount = "7700213091"
    static let bankHolder = "Juan Pablo Granda Rojas"
    static let bankRuc = "1150052023"
    static let bankEmail = "jagoopedidos@gmail.com"
}

enum JagooTheme {
    static let greenDark = Color(red: 0/255, green: 175/255, blue: 87/255)      // #00AF57
    static let greenMid = Color(red: 0/255, green: 138/255, blue: 68/255)       // #008A44
    static let greenSoft = Color(red: 230/255, green: 249/255, blue: 238/255)   // #E6F9EE
    static let yellow = Color(red: 255/255, green: 214/255, blue: 0/255)        // #FFD600
    static let background = Color(red: 245/255, green: 247/255, blue: 245/255)  // #F5F7F5
    static let textPrimary = Color(red: 20/255, green: 30/255, blue: 25/255)
    static let textSecondary = Color(red: 95/255, green: 108/255, blue: 101/255)
}
