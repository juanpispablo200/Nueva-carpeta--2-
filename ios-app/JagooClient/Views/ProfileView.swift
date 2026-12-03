import SwiftUI
import PhotosUI
import UIKit

struct ProfileView: View {
    @EnvironmentObject var store: JagooStore
    @EnvironmentObject var pushManager: PushNotificationManager
    @Environment(\.openURL) private var openURL

    @State private var selectedPhoto: PhotosPickerItem?
    @State private var showEditSheet = false
    @State private var editName = ""
    @State private var editPhone = ""
    @State private var showAddressesSheet = false
    @State private var newAddrLabel = "Casa"
    @State private var newAddrFull = ""
    @State private var showFavoritesSheet = false
    @State private var showHelpSheet = false
    @State private var showDeleteAlert = false
    @State private var isDeletingAccount = false

    private var favoriteRestaurants: [Restaurant] {
        store.restaurants.filter { store.favoriteRestaurantIds.contains($0.id) }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 0) {
                    // Cabecera verde perfil
                    VStack(alignment: .leading, spacing: 14) {
                        Text("Mi Perfil")
                            .font(.title2.bold())
                            .foregroundColor(.white)

                        HStack(spacing: 14) {
                            PhotosPicker(selection: $selectedPhoto, matching: .images) {
                                ZStack(alignment: .bottomTrailing) {
                                    if let data = store.avatarData, let uiImage = UIImage(data: data) {
                                        Image(uiImage: uiImage)
                                            .resizable()
                                            .scaledToFill()
                                            .frame(width: 68, height: 68)
                                            .clipShape(Circle())
                                    } else {
                                        Circle()
                                            .fill(Color.white.opacity(0.2))
                                            .frame(width: 68, height: 68)
                                            .overlay(
                                                Image(systemName: "person.fill")
                                                    .font(.title2)
                                                    .foregroundColor(.white)
                                            )
                                    }
                                    Image(systemName: "camera.fill")
                                        .font(.caption2)
                                        .foregroundColor(JagooTheme.greenDark)
                                        .padding(6)
                                        .background(Color.white)
                                        .clipShape(Circle())
                                }
                                .overlay(Circle().stroke(JagooTheme.yellow, lineWidth: 2))
                            }
                            .onChange(of: selectedPhoto) { item in
                                Task {
                                    if let data = try? await item?.loadTransferable(type: Data.self) {
                                        store.saveAvatar(data)
                                    }
                                }
                            }

                            VStack(alignment: .leading, spacing: 3) {
                                Text(store.profile.fullName.isEmpty ? "Usuario Jagoo" : store.profile.fullName)
                                    .font(.headline.bold())
                                    .foregroundColor(.white)
                                Text(store.profile.phone.isEmpty ? store.userEmail : store.profile.phone)
                                    .font(.caption)
                                    .foregroundColor(.white.opacity(0.85))
                            }

                            Spacer()

                            Button {
                                editName = store.profile.fullName
                                editPhone = store.profile.phone
                                showEditSheet = true
                            } label: {
                                Label("Editar", systemImage: "pencil")
                                    .font(.caption.bold())
                                    .foregroundColor(.white)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 7)
                                    .background(Color.white.opacity(0.18))
                                    .clipShape(Capsule())
                            }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            ProgressView(value: Double(store.profileCompletionPercent), total: 100)
                                .tint(JagooTheme.yellow)
                            Text("Completa tu perfil (\(store.profileCompletionPercent)%)")
                                .font(.caption2)
                                .foregroundColor(.white.opacity(0.9))
                        }
                    }
                    .padding(18)
                    .background(JagooTheme.greenDark.ignoresSafeArea(edges: .top))

                    // Hoja blanca con accesos funcionales
                    VStack(spacing: 0) {
                        Button { showAddressesSheet = true } label: {
                            menuRow(
                                icon: "mappin.and.ellipse",
                                title: "Mis Direcciones",
                                subtitle: store.addresses.isEmpty
                                    ? "Administra tus ubicaciones de entrega"
                                    : "\(store.addresses.count) dirección(es) guardada(s)"
                            )
                        }
                        Divider().padding(.leading, 56)

                        Button { store.selectedTab = 2 } label: {
                            menuRow(icon: "clock.arrow.circlepath", title: "Historial de Pedidos", subtitle: "Ver pedidos anteriores y calificar")
                        }
                        Divider().padding(.leading, 56)

                        Button { showFavoritesSheet = true } label: {
                            menuRow(
                                icon: "heart.fill",
                                title: "Negocios Favoritos",
                                subtitle: favoriteRestaurants.isEmpty
                                    ? "Tus tiendas y restaurantes favoritos"
                                    : "\(favoriteRestaurants.count) negocio(s) guardado(s)"
                            )
                        }
                        Divider().padding(.leading, 56)

                        Button {
                            if pushManager.authorizationStatus == .denied,
                               let url = URL(string: UIApplication.openSettingsURLString) {
                                openURL(url)
                            } else {
                                pushManager.requestAuthorizationAndRegister()
                            }
                        } label: {
                            menuRow(
                                icon: "bell.fill",
                                title: "Notificaciones Push",
                                subtitle: pushStatusText
                            )
                        }
                        Divider().padding(.leading, 56)

                        Button { showHelpSheet = true } label: {
                            menuRow(icon: "questionmark.circle.fill", title: "Ayuda, Privacidad y Términos", subtitle: AppConfig.supportEmail)
                        }
                        Divider()

                        Button {
                            store.signOut()
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "rectangle.portrait.and.arrow.right")
                                    .foregroundColor(.red)
                                    .frame(width: 36, height: 36)
                                    .background(Color.red.opacity(0.1))
                                    .clipShape(Circle())
                                Text("Cerrar sesión")
                                    .font(.subheadline.bold())
                                    .foregroundColor(.red)
                                Spacer()
                            }
                            .padding(14)
                        }

                        Divider()

                        Button {
                            showDeleteAlert = true
                        } label: {
                            HStack(spacing: 12) {
                                Image(systemName: "trash.fill")
                                    .foregroundColor(.red.opacity(0.85))
                                    .frame(width: 36, height: 36)
                                    .background(Color.red.opacity(0.08))
                                    .clipShape(Circle())
                                Text(isDeletingAccount ? "Eliminando cuenta..." : "Eliminar mi cuenta")
                                    .font(.footnote.bold())
                                    .foregroundColor(.red.opacity(0.85))
                                Spacer()
                            }
                            .padding(14)
                        }
                        .disabled(isDeletingAccount)
                    }
                    .background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 22))
                    .padding(16)
                }
            }
            .background(JagooTheme.background)
            .toolbar(.hidden, for: .navigationBar)
            .alert("¿Eliminar tu cuenta?", isPresented: $showDeleteAlert) {
                Button("Cancelar", role: .cancel) {}
                Button("Eliminar permanentemente", role: .destructive) {
                    Task {
                        isDeletingAccount = true
                        _ = await store.deleteAccount()
                        isDeletingAccount = false
                    }
                }
            } message: {
                Text("Esta acción eliminará tu cuenta y tus datos personales de Jagoo y no se puede deshacer.")
            }
            .sheet(isPresented: $showEditSheet) {
                NavigationStack {
                    Form {
                        Section("Tus datos") {
                            TextField("Nombre completo", text: $editName)
                            TextField("Teléfono", text: $editPhone)
                                .keyboardType(.phonePad)
                        }
                    }
                    .navigationTitle("Editar perfil")
                    .toolbar {
                        ToolbarItem(placement: .cancellationAction) {
                            Button("Cancelar") { showEditSheet = false }
                        }
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Guardar") {
                                Task {
                                    if await store.saveProfile(fullName: editName, phone: editPhone) {
                                        showEditSheet = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .sheet(isPresented: $showAddressesSheet) {
                NavigationStack {
                    List {
                        Section("Agregar nueva dirección") {
                            TextField("Etiqueta (Ej. Casa, Trabajo)", text: $newAddrLabel)
                            TextField("Dirección completa y referencia", text: $newAddrFull)
                            Button("Guardar dirección") {
                                Task {
                                    let label = newAddrLabel.trimmingCharacters(in: .whitespacesAndNewlines)
                                    let full = newAddrFull.trimmingCharacters(in: .whitespacesAndNewlines)
                                    guard !full.isEmpty else { return }
                                    if await store.addAddress(label: label.isEmpty ? "Casa" : label, fullAddress: full) {
                                        newAddrFull = ""
                                    }
                                }
                            }
                            .foregroundColor(JagooTheme.greenDark)
                            .disabled(newAddrFull.trimmingCharacters(in: .whitespaces).isEmpty)
                        }

                        Section("Direcciones guardadas") {
                            if store.addresses.isEmpty {
                                Text("Todavía no tienes direcciones guardadas.")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            } else {
                                ForEach(store.addresses) { addr in
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(addr.label).font(.subheadline.bold())
                                        Text(addr.fullAddress).font(.caption).foregroundColor(.secondary)
                                    }
                                }
                                .onDelete { idxSet in
                                    for idx in idxSet {
                                        let id = store.addresses[idx].id
                                        Task { await store.deleteAddress(id: id) }
                                    }
                                }
                            }
                        }
                    }
                    .navigationTitle("Mis Direcciones")
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Listo") { showAddressesSheet = false }
                        }
                    }
                }
            }
            .sheet(isPresented: $showFavoritesSheet) {
                NavigationStack {
                    List {
                        if favoriteRestaurants.isEmpty {
                            Text("Aún no has marcado negocios favoritos.")
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                        } else {
                            ForEach(favoriteRestaurants) { rest in
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(rest.name).font(.subheadline.bold())
                                        Text("\(rest.category) • \(rest.deliveryTime)")
                                            .font(.caption)
                                            .foregroundColor(.secondary)
                                    }
                                    Spacer()
                                    Button {
                                        Task { await store.toggleFavorite(restaurantId: rest.id) }
                                    } label: {
                                        Image(systemName: "heart.fill")
                                            .foregroundColor(.red)
                                    }
                                }
                            }
                        }
                    }
                    .navigationTitle("Negocios Favoritos")
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Listo") { showFavoritesSheet = false }
                        }
                    }
                }
            }
            .sheet(isPresented: $showHelpSheet) {
                NavigationStack {
                    List {
                        Section("Contacto y Soporte") {
                            if let mailUrl = URL(string: "mailto:\(AppConfig.supportEmail)") {
                                Link(destination: mailUrl) {
                                    Label(AppConfig.supportEmail, systemImage: "envelope.fill")
                                }
                            }
                        }
                        Section("Documentos Legales") {
                            if let privacyUrl = URL(string: "\(AppConfig.webBaseUrl)/privacidad") {
                                Link(destination: privacyUrl) {
                                    Label("Política de Privacidad", systemImage: "hand.raised.fill")
                                }
                            }
                            if let termsUrl = URL(string: "\(AppConfig.webBaseUrl)/terminos") {
                                Link(destination: termsUrl) {
                                    Label("Términos y Condiciones", systemImage: "doc.text.fill")
                                }
                            }
                        }
                    }
                    .navigationTitle("Ayuda y Legal")
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Listo") { showHelpSheet = false }
                        }
                    }
                }
            }
        }
    }

    private var pushStatusText: String {
        switch pushManager.authorizationStatus {
        case .authorized, .provisional, .ephemeral:
            return "Activas para seguimiento de pedidos"
        case .denied:
            return "Desactivadas (toca para abrir Ajustes)"
        default:
            return "Toca para activar alertas de pedidos"
        }
    }

    private func menuRow(icon: String, title: String, subtitle: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .foregroundColor(JagooTheme.greenDark)
                .frame(width: 36, height: 36)
                .background(JagooTheme.greenSoft)
                .clipShape(Circle())
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.subheadline.bold()).foregroundColor(JagooTheme.textPrimary)
                Text(subtitle).font(.caption).foregroundColor(JagooTheme.textSecondary)
            }
            Spacer()
            Image(systemName: "chevron.right").font(.caption).foregroundColor(.gray)
        }
        .padding(14)
    }
}
