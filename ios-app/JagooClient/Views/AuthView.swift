import SwiftUI

struct AuthView: View {
    @EnvironmentObject var store: JagooStore
    @State private var isRegister = false
    @State private var email = ""
    @State private var password = ""
    @State private var showPassword = false
    @State private var fullName = ""
    @State private var phone = ""
    @State private var isSubmitting = false
    @State private var resetMessage: String?

    private let accentGold = Color(red: 1.0, green: 200/255, blue: 40/255)
    private let heroDark = Color(red: 7/255, green: 62/255, blue: 30/255)
    private let heroLight = Color(red: 14/255, green: 97/255, blue: 49/255)
    private let fieldBg = Color(red: 242/255, green: 244/255, blue: 243/255)

    var body: some View {
        ZStack(alignment: .top) {
            LinearGradient(
                colors: [heroDark, heroLight, heroDark],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            .ignoresSafeArea()

            // Ruta curva punteada amarilla sobre el hero
            Canvas { context, size in
                let w = size.width
                let h = min(size.height, 360)

                for i in 1...4 {
                    var vLine = Path()
                    let x = w * CGFloat(i) / 5
                    vLine.move(to: CGPoint(x: x, y: 0))
                    vLine.addLine(to: CGPoint(x: x, y: h))
                    context.stroke(vLine, with: .color(.white.opacity(0.05)), lineWidth: 1)
                }

                let node1 = CGPoint(x: w * 0.52, y: h * 0.45)
                let node2 = CGPoint(x: w * 0.94, y: h * 0.34)
                var route = Path()
                route.move(to: CGPoint(x: 0, y: h * 0.48))
                route.addCurve(
                    to: node1,
                    control1: CGPoint(x: w * 0.18, y: h * 0.40),
                    control2: CGPoint(x: w * 0.34, y: h * 0.56)
                )
                route.addCurve(
                    to: node2,
                    control1: CGPoint(x: w * 0.68, y: h * 0.30),
                    control2: CGPoint(x: w * 0.80, y: h * 0.24)
                )
                context.stroke(
                    route,
                    with: .color(accentGold.opacity(0.75)),
                    style: StrokeStyle(lineWidth: 3.5, lineCap: .round, dash: [2, 10])
                )

                context.fill(Path(ellipseIn: CGRect(x: node1.x - 11, y: node1.y - 11, width: 22, height: 22)), with: .color(accentGold))
                context.fill(Path(ellipseIn: CGRect(x: node1.x - 4, y: node1.y - 4, width: 8, height: 8)), with: .color(heroDark))
                context.fill(Path(ellipseIn: CGRect(x: node2.x - 7, y: node2.y - 7, width: 14, height: 14)), with: .color(accentGold))
            }
            .frame(height: 360)
            .ignoresSafeArea(edges: .top)

            ScrollView(showsIndicators: false) {
                VStack(spacing: 0) {
                    // Hero superior
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 10) {
                            Image(systemName: "scooter")
                                .font(.headline.bold())
                                .foregroundColor(heroDark)
                                .frame(width: 40, height: 40)
                                .background(accentGold)
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            Text("jagoo")
                                .font(.system(size: 24, weight: .black, design: .rounded))
                                .foregroundColor(.white)
                        }
                        .padding(.top, 16)

                        Spacer().frame(height: 52)

                        Text("Pide fácil.")
                            .font(.system(size: 36, weight: .black, design: .rounded))
                            .foregroundColor(.white)
                        Text("Llega rápido.")
                            .font(.system(size: 36, weight: .black, design: .rounded))
                            .foregroundColor(accentGold)

                        Text("Los restaurantes de tu ciudad, a un toque.\nSigue tu pedido en vivo.")
                            .font(.subheadline)
                            .foregroundColor(.white.opacity(0.85))
                            .padding(.top, 4)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 24)
                    .padding(.bottom, 22)

                    // Hoja blanca inferior
                    VStack(alignment: .leading, spacing: 14) {
                        Capsule()
                            .fill(Color.gray.opacity(0.3))
                            .frame(width: 42, height: 4)
                            .frame(maxWidth: .infinity)
                            .padding(.bottom, 4)

                        Text(isRegister ? "Crear cuenta" : "Inicia sesión")
                            .font(.title2.bold())
                            .foregroundColor(JagooTheme.textPrimary)
                        Text(isRegister ? "Completa tus datos para empezar" : "Bienvenido de vuelta")
                            .font(.subheadline)
                            .foregroundColor(JagooTheme.textSecondary)

                        if isRegister {
                            fieldLabel("NOMBRE COMPLETO")
                            TextField("Tu nombre", text: $fullName)
                                .padding(14)
                                .background(fieldBg)
                                .clipShape(RoundedRectangle(cornerRadius: 14))

                            fieldLabel("TELÉFONO")
                            TextField("+593 999 999 999", text: $phone)
                                .keyboardType(.phonePad)
                                .padding(14)
                                .background(fieldBg)
                                .clipShape(RoundedRectangle(cornerRadius: 14))
                        }

                        fieldLabel("CORREO ELECTRÓNICO")
                        HStack(spacing: 10) {
                            Image(systemName: "envelope")
                                .foregroundColor(.gray)
                            TextField("tucorreo@ejemplo.com", text: $email)
                                .keyboardType(.emailAddress)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                        }
                        .padding(14)
                        .background(fieldBg)
                        .clipShape(RoundedRectangle(cornerRadius: 14))

                        fieldLabel("CONTRASEÑA")
                        HStack(spacing: 10) {
                            Image(systemName: "lock")
                                .foregroundColor(.gray)
                            if showPassword {
                                TextField("Tu contraseña", text: $password)
                            } else {
                                SecureField("Tu contraseña", text: $password)
                            }
                            Button { showPassword.toggle() } label: {
                                Image(systemName: showPassword ? "eye.slash" : "eye")
                                    .foregroundColor(.gray)
                            }
                        }
                        .padding(14)
                        .background(fieldBg)
                        .clipShape(RoundedRectangle(cornerRadius: 14))

                        if !isRegister {
                            HStack {
                                Spacer()
                                Button("¿Olvidaste tu contraseña?") {
                                    Task {
                                        let trimmed = email.trimmingCharacters(in: .whitespacesAndNewlines)
                                        guard !trimmed.isEmpty else {
                                            resetMessage = "Ingresa primero tu correo electrónico."
                                            return
                                        }
                                        if let err = await store.resetPassword(email: trimmed) {
                                            resetMessage = err
                                        } else {
                                            resetMessage = "Te enviamos un correo para restablecer tu contraseña."
                                        }
                                    }
                                }
                                .font(.caption.bold())
                                .foregroundColor(heroDark)
                            }
                        }

                        if let resetMsg = resetMessage {
                            Text(resetMsg)
                                .font(.footnote.weight(.semibold))
                                .foregroundColor(heroDark)
                                .frame(maxWidth: .infinity, alignment: .center)
                        }

                        if let err = store.errorMessage {
                            Text(err)
                                .font(.footnote.weight(.semibold))
                                .foregroundColor(.red)
                                .frame(maxWidth: .infinity, alignment: .center)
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
                                    ProgressView().tint(heroDark)
                                } else {
                                    Text(isRegister ? "Registrarme" : "Ingresar")
                                        .font(.headline.bold())
                                }
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 16)
                            .background(accentGold)
                            .foregroundColor(Color(red: 18/255, green: 26/255, blue: 21/255))
                            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        }
                        .disabled(
                            isSubmitting || email.isEmpty || password.isEmpty ||
                            (isRegister && (fullName.trimmingCharacters(in: .whitespaces).isEmpty || phone.filter { $0.isNumber }.count < 9))
                        )
                        .padding(.top, 6)

                        Button {
                            isRegister.toggle()
                            store.errorMessage = nil
                        } label: {
                            Text(isRegister ? "Ya tengo cuenta · Iniciar sesión" : "Crear una cuenta nueva")
                                .font(.subheadline.bold())
                                .foregroundColor(heroDark)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 15)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .stroke(heroDark.opacity(0.45), lineWidth: 1.2)
                                )
                        }
                    }
                    .padding(24)
                    .background(Color.white)
                    .clipShape(RoundedCornerShape(corners: [.topLeft, .topRight], radius: 28))
                }
            }
        }
    }

    private func fieldLabel(_ text: String) -> some View {
        Text(text)
            .font(.caption2.bold())
            .foregroundColor(.gray)
            .padding(.top, 4)
    }
}
