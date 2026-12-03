import SwiftUI
import PhotosUI

struct ProfileView: View {
    @EnvironmentObject var store: JagooStore
    @State private var selectedPhoto: PhotosPickerItem?
    @State private var showEditSheet = false
    @State private var editName = ""
    @State private var editPhone = ""
    @State private var showDeleteAlert = false
    @State private var isDeletingAccount = false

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

                    // Hoja blanca con accesos
                    VStack(spacing: 0) {
                        menuRow(icon: "mappin.and.ellipse", title: "Mis Direcciones", subtitle: "Administra tus ubicaciones de entrega")
                        Divider().padding(.leading, 56)
                        Button { store.selectedTab = 2 } label: {
                            menuRow(icon: "clock.arrow.circlepath", title: "Historial de Pedidos", subtitle: "Ver pedidos anteriores")
                        }
                        Divider().padding(.leading, 56)
                        menuRow(icon: "heart.fill", title: "Negocios Favoritos", subtitle: "Tus tiendas y restaurantes favoritos")
                        Divider().padding(.leading, 56)
                        menuRow(icon: "creditcard.fill", title: "Métodos de Pago", subtitle: "Efectivo y transferencia bancaria")
                        Divider().padding(.leading, 56)
                        menuRow(icon: "bell.fill", title: "Notificaciones", subtitle: "Alertas de pedidos y promociones")
                        Divider().padding(.leading, 56)
                        menuRow(icon: "questionmark.circle.fill", title: "Centro de Ayuda", subtitle: "Preguntas frecuentes y soporte")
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
