import SwiftUI

struct AuthView: View {
    @EnvironmentObject var store: JagooStore
    @State private var isRegister = false
    @State private var email = ""
    @State private var password = ""
    @State private var fullName = ""
    @State private var phone = ""
    @State private var isSubmitting = false

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [JagooTheme.greenDark, JagooTheme.greenMid],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            ScrollView {
                VStack(spacing: 24) {
                    VStack(spacing: 8) {
                        HStack(spacing: 0) {
                            Text("Jagoo")
                                .font(.system(size: 42, weight: .black, design: .rounded))
                                .foregroundColor(.white)
                            Text(".")
                                .font(.system(size: 42, weight: .black, design: .rounded))
                                .foregroundColor(JagooTheme.yellow)
                        }
                        Text("Tu delivery en Ecuador")
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.85))
                    }
                    .padding(.top, 52)

                    VStack(spacing: 16) {
                        Text(isRegister ? "Crear cuenta" : "Iniciar sesión")
                            .font(.title2.bold())
                            .foregroundColor(JagooTheme.textPrimary)
                            .frame(maxWidth: .infinity, alignment: .leading)

                        if isRegister {
                            TextField("Nombre completo", text: $fullName)
                                .textFieldStyle(.roundedBorder)
                            TextField("Teléfono (+593...)", text: $phone)
                                .keyboardType(.phonePad)
                                .textFieldStyle(.roundedBorder)
                        }

                        TextField("Correo electrónico", text: $email)
                            .keyboardType(.emailAddress)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .textFieldStyle(.roundedBorder)

                        SecureField("Contraseña", text: $password)
                            .textFieldStyle(.roundedBorder)

                        if let err = store.errorMessage {
                            Text(err)
                                .font(.footnote)
                                .foregroundColor(.red)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }

                        Button {
                            Task {
                                isSubmitting = true
                                if isRegister {
                                    await store.signUp(email: email, password: password, fullName: fullName, phone: phone)
                                } else {
                                    await store.signIn(email: email, password: password)
                                }
                                isSubmitting = false
                            }
                        } label: {
                            HStack {
                                if isSubmitting {
                                    ProgressView().tint(.white)
                                } else {
                                    Text(isRegister ? "Registrarme" : "Entrar")
                                        .font(.headline)
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                            .background(JagooTheme.greenDark)
                            .foregroundColor(.white)
                            .clipShape(Capsule())
                        }
                        .disabled(isSubmitting || email.isEmpty || password.isEmpty)

                        Button {
                            isRegister.toggle()
                            store.errorMessage = nil
                        } label: {
                            Text(isRegister ? "¿Ya tienes cuenta? Inicia sesión" : "¿Nuevo en Jagoo? Crea tu cuenta")
                                .font(.footnote.weight(.semibold))
                                .foregroundColor(JagooTheme.greenDark)
                        }
                    }
                    .padding(24)
                    .background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                    .shadow(color: .black.opacity(0.15), radius: 18, y: 8)
                    .padding(.horizontal, 20)
                }
            }
        }
    }
}
