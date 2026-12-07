import SwiftUI
import PhotosUI

struct CartView: View {
    @EnvironmentObject var store: JagooStore
    @State private var showCheckout = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack {
                    Text("Tu Carrito")
                        .font(.title2.bold())
                        .foregroundColor(JagooTheme.greenDark)
                    Spacer()
                    if let firstStore = store.cartItems.first?.restaurantName {
                        Label(firstStore, systemImage: "mappin.and.ellipse")
                            .font(.caption.bold())
                            .foregroundColor(JagooTheme.greenDark)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Color.white)
                            .clipShape(Capsule())
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 14)

                if store.cartItems.isEmpty {
                    Spacer()
                    VStack(spacing: 14) {
                        Image(systemName: "cart.fill")
                            .font(.system(size: 56))
                            .foregroundColor(JagooTheme.greenDark)
                            .padding(24)
                            .background(JagooTheme.greenSoft)
                            .clipShape(Circle())

                        Text("Tu carrito está vacío")
                            .font(.title3.bold())
                            .foregroundColor(JagooTheme.textPrimary)

                        Text("Explora tus negocios favoritos y agrega tus productos preferidos.")
                            .font(.subheadline)
                            .foregroundColor(JagooTheme.textSecondary)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 32)

                        Button {
                            store.selectedTab = 0
                        } label: {
                            Text("Explorar tiendas y restaurantes")
                                .font(.headline)
                                .foregroundColor(.white)
                                .padding(.horizontal, 24)
                                .padding(.vertical, 14)
                                .background(JagooTheme.greenDark)
                                .clipShape(Capsule())
                        }
                        .padding(.top, 8)
                    }
                    Spacer()
                } else {
                    ScrollView {
                        VStack(spacing: 12) {
                            ForEach(store.cartItems) { item in
                                HStack(spacing: 12) {
                                    AsyncImage(url: URL(string: item.dish.imageUrl)) { phase in
                                        if let img = phase.image {
                                            img.resizable().scaledToFill()
                                        } else {
                                            JagooTheme.greenSoft
                                        }
                                    }
                                    .frame(width: 58, height: 58)
                                    .clipShape(RoundedRectangle(cornerRadius: 12))

                                    VStack(alignment: .leading, spacing: 4) {
                                        Text(item.dish.name)
                                            .font(.subheadline.bold())
                                            .foregroundColor(JagooTheme.textPrimary)
                                            .lineLimit(1)
                                        Text(String(format: "$%.2f", item.dish.price))
                                            .font(.subheadline.bold())
                                            .foregroundColor(JagooTheme.greenDark)
                                    }
                                    Spacer()
                                    HStack(spacing: 8) {
                                        Button { store.updateQuantity(dishId: item.dish.id, delta: -1) } label: {
                                            Image(systemName: "minus")
                                                .font(.caption.bold())
                                                .frame(width: 28, height: 28)
                                                .background(Color.red.opacity(0.12))
                                                .foregroundColor(.red)
                                                .clipShape(Circle())
                                        }
                                        Text("\(item.quantity)")
                                            .font(.subheadline.bold())
                                        Button { store.updateQuantity(dishId: item.dish.id, delta: 1) } label: {
                                            Image(systemName: "plus")
                                                .font(.caption.bold())
                                                .frame(width: 28, height: 28)
                                                .background(JagooTheme.greenDark)
                                                .foregroundColor(.white)
                                                .clipShape(Circle())
                                        }
                                    }
                                }
                                .padding(12)
                                .background(Color.white)
                                .clipShape(RoundedRectangle(cornerRadius: 16))
                                .shadow(color: .black.opacity(0.05), radius: 6, y: 2)
                            }

                            VStack(spacing: 8) {
                                summaryRow("Subtotal", store.cartSubtotal)
                                summaryRow("Envío del negocio", store.cartDeliveryFee)
                                Divider()
                                HStack {
                                    Text("Total a pagar")
                                        .font(.headline.bold())
                                        .foregroundColor(JagooTheme.greenDark)
                                    Spacer()
                                    Text(String(format: "$%.2f", store.cartTotal))
                                        .font(.title3.bold())
                                        .foregroundColor(JagooTheme.greenDark)
                                }
                            }
                            .padding(16)
                            .background(Color.white)
                            .clipShape(RoundedRectangle(cornerRadius: 16))

                            Button {
                                showCheckout = true
                            } label: {
                                Text("Continuar al Pago")
                                    .font(.headline)
                                    .foregroundColor(.white)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 15)
                                    .background(JagooTheme.greenDark)
                                    .clipShape(Capsule())
                            }
                            .padding(.top, 4)
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 24)
                    }
                }
            }
            .background(JagooTheme.background)
            .navigationDestination(isPresented: $showCheckout) {
                CheckoutView()
            }
        }
    }

    private func summaryRow(_ title: String, _ amount: Double) -> some View {
        HStack {
            Text(title).font(.subheadline).foregroundColor(JagooTheme.textSecondary)
            Spacer()
            Text(String(format: "$%.2f", amount)).font(.subheadline.weight(.semibold))
        }
    }
}

struct CheckoutView: View {
    @EnvironmentObject var store: JagooStore
    @EnvironmentObject var locationManager: LocationManager
    @Environment(\.dismiss) private var dismiss

    @State private var paymentMethod = "cash"
    @State private var addressInput = ""
    @State private var cedulaInput = ""
    @State private var birthDateInput = Calendar.current.date(byAdding: .year, value: -20, to: Date()) ?? Date()
    @State private var selectedIdPhotoItem: PhotosPickerItem?
    @State private var idPhotoData: Data?
    @State private var ageConsentAccepted = false
    @State private var distanceDeliveryFee: Double?
    @State private var distanceKm: Double?
    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var transferProofData: Data?
    @State private var selectedPrescriptionItem: PhotosPickerItem?
    @State private var prescriptionData: Data?
    @State private var couponInput = ""
    @State private var appliedCouponCode: String?
    @State private var couponDiscount: Double = 0
    @State private var couponFeedback: String?
    @State private var isCheckingCoupon = false

    private var activeDeliveryFee: Double {
        distanceDeliveryFee ?? store.cartDeliveryFee
    }

    private var effectiveTotal: Double {
        max(0, store.cartSubtotal + activeDeliveryFee - couponDiscount)
    }

    private var isAdultFromPicker: Bool {
        let years = Calendar.current.dateComponents([.year], from: birthDateInput, to: Date()).year ?? 0
        return years >= 18
    }

    private var birthDateIso: String {
        let f = DateFormatter()
        f.dateFormat = "yyyy-MM-dd"
        f.locale = Locale(identifier: "en_US_POSIX")
        return f.string(from: birthDateInput)
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // Dirección de entrega y zona
                VStack(alignment: .leading, spacing: 10) {
                    Label("Dirección de entrega", systemImage: "mappin.and.ellipse")
                        .font(.subheadline.bold())
                        .foregroundColor(JagooTheme.greenDark)
                    if !store.addresses.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(store.addresses) { saved in
                                    Button {
                                        addressInput = saved.fullAddress
                                    } label: {
                                        Label(saved.label, systemImage: "house.fill")
                                            .font(.caption.bold())
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 6)
                                            .background(addressInput == saved.fullAddress ? JagooTheme.greenDark : JagooTheme.greenSoft)
                                            .foregroundColor(addressInput == saved.fullAddress ? .white : JagooTheme.greenDark)
                                            .clipShape(Capsule())
                                    }
                                }
                            }
                        }
                    }
                    TextField("Ej. Calle principal y referencia", text: $addressInput)
                        .textFieldStyle(.roundedBorder)

                    if !store.zones.isEmpty {
                        Picker("Zona de entrega", selection: Binding(
                            get: { store.selectedZoneId ?? store.zones.first?.id ?? "" },
                            set: { store.selectedZoneId = $0 }
                        )) {
                            ForEach(store.zones) { zone in
                                Text("\(zone.name) ($\(String(format: "%.2f", zone.fee)))").tag(zone.id)
                            }
                        }
                        .pickerStyle(.menu)
                        .tint(JagooTheme.greenDark)
                    }
                }
                .padding(16)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 18))

                // Método de pago unificado
                VStack(alignment: .leading, spacing: 12) {
                    Label("Método de pago", systemImage: "creditcard.fill")
                        .font(.subheadline.bold())
                        .foregroundColor(JagooTheme.greenDark)

                    paymentOption(
                        id: "cash",
                        title: "Efectivo al recibir",
                        subtitle: "Pagas al repartidor cuando llega tu pedido"
                    )

                    paymentOption(
                        id: "transfer",
                        title: "Transferencia bancaria",
                        subtitle: "Subes el comprobante y lo verificamos."
                    )

                    if paymentMethod == "transfer" {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(String(format: "Monto a depositar: $%.2f", effectiveTotal))
                                .font(.headline.bold())
                                .foregroundColor(JagooTheme.greenDark)
                            Text("Banco: \(store.bankSettings["bank_name"] ?? AppConfig.bankName)")
                            Text("Cuenta \(store.bankSettings["bank_account_type"] ?? "Ahorros"): \(store.bankSettings["bank_account_number"] ?? AppConfig.bankAccount)")
                            Text("A nombre de: \(store.bankSettings["bank_account_holder"] ?? AppConfig.bankHolder)")
                            Text("CI/RUC: \(store.bankSettings["bank_ruc"] ?? AppConfig.bankRuc)")

                            PhotosPicker(selection: $selectedPhotoItem, matching: .images) {
                                HStack {
                                    Image(systemName: transferProofData == nil ? "camera.fill" : "checkmark.circle.fill")
                                    Text(transferProofData == nil ? "Subir comprobante de transferencia" : "Comprobante adjuntado")
                                        .font(.subheadline.bold())
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 11)
                                .background(Color.white)
                                .foregroundColor(JagooTheme.greenDark)
                                .clipShape(Capsule())
                                .shadow(color: .black.opacity(0.06), radius: 4, y: 2)
                            }
                            .padding(.top, 4)
                            .onChange(of: selectedPhotoItem) { newItem in
                                Task {
                                    transferProofData = try? await newItem?.loadTransferable(type: Data.self)
                                }
                            }
                        }
                        .font(.footnote)
                        .foregroundColor(JagooTheme.textPrimary)
                        .padding(14)
                        .background(JagooTheme.greenSoft)
                        .clipShape(RoundedRectangle(cornerRadius: 14))
                    }
                }
                .padding(16)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 18))

                // Verificación +18 si lleva licores (cédula, fecha de nacimiento, foto privada y consentimiento)
                if store.cartHasAgeRestricted {
                    VStack(alignment: .leading, spacing: 10) {
                        Label("Verificación única de edad (+18)", systemImage: "person.badge.shield.checkmark.fill")
                            .font(.subheadline.bold())
                            .foregroundColor(JagooTheme.greenDark)

                        Text("Solo se solicita una vez. Tu foto de cédula se guarda de forma privada y solo el administrador autorizado la revisa.")
                            .font(.caption)
                            .foregroundColor(JagooTheme.textSecondary)

                        TextField("Número de cédula ecuatoriana (10 dígitos)", text: $cedulaInput)
                            .keyboardType(.numberPad)
                            .textFieldStyle(.roundedBorder)

                        if !cedulaInput.isEmpty && !EcuadorCedulaValidator.isValid(cedulaInput) {
                            Text("Ingresa una cédula ecuatoriana válida (10 dígitos).")
                                .font(.caption)
                                .foregroundColor(.red)
                        }

                        DatePicker(
                            "Fecha de nacimiento",
                            selection: $birthDateInput,
                            in: ...Date(),
                            displayedComponents: .date
                        )
                        .font(.subheadline)
                        .tint(JagooTheme.greenDark)

                        if !isAdultFromPicker {
                            Text("Compra bloqueada: la venta de bebidas alcohólicas está prohibida para menores de 18 años.")
                                .font(.caption.bold())
                                .foregroundColor(.red)
                        }

                        PhotosPicker(selection: $selectedIdPhotoItem, matching: .images) {
                            HStack {
                                Image(systemName: idPhotoData == nil ? "camera.fill" : "checkmark.circle.fill")
                                Text(idPhotoData == nil ? "Subir foto de tu cédula" : "Foto de cédula adjuntada ✓")
                                    .font(.subheadline.bold())
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(JagooTheme.greenSoft)
                            .foregroundColor(JagooTheme.greenDark)
                            .clipShape(Capsule())
                        }
                        .onChange(of: selectedIdPhotoItem) { newItem in
                            Task {
                                idPhotoData = try? await newItem?.loadTransferable(type: Data.self)
                            }
                        }

                        Toggle(isOn: $ageConsentAccepted) {
                            Text("Autorizo a Jagoo a almacenar y verificar mi cédula de forma confidencial solo para confirmar mayoría de edad (+18) conforme a la Ley de Protección de Datos Personales.")
                                .font(.caption2)
                                .foregroundColor(JagooTheme.textPrimary)
                        }
                        .tint(JagooTheme.greenDark)
                    }
                    .padding(16)
                    .background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 18))
                }

                // Receta médica obligatoria si lleva medicamentos controlados
                if store.cartRequiresPrescription {
                    VStack(alignment: .leading, spacing: 8) {
                        Label("Receta médica requerida", systemImage: "cross.case.fill")
                            .font(.subheadline.bold())
                            .foregroundColor(JagooTheme.greenDark)
                        Text("Este pedido incluye productos de farmacia que requieren receta médica vigente.")
                            .font(.caption)
                            .foregroundColor(JagooTheme.textSecondary)
                        PhotosPicker(selection: $selectedPrescriptionItem, matching: .images) {
                            HStack {
                                Image(systemName: prescriptionData == nil ? "doc.viewfinder" : "checkmark.circle.fill")
                                Text(prescriptionData == nil ? "Adjuntar foto de receta médica" : "Receta adjuntada")
                                    .font(.subheadline.bold())
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 11)
                            .background(JagooTheme.greenSoft)
                            .foregroundColor(JagooTheme.greenDark)
                            .clipShape(Capsule())
                        }
                        .onChange(of: selectedPrescriptionItem) { newItem in
                            Task {
                                prescriptionData = try? await newItem?.loadTransferable(type: Data.self)
                            }
                        }
                    }
                    .padding(16)
                    .background(Color.white)
                    .clipShape(RoundedRectangle(cornerRadius: 18))
                }

                // Cupón de descuento
                VStack(alignment: .leading, spacing: 8) {
                    Label("Cupón de descuento", systemImage: "tag.fill")
                        .font(.subheadline.bold())
                        .foregroundColor(JagooTheme.greenDark)
                    HStack(spacing: 8) {
                        TextField("Ingresa tu código", text: $couponInput)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .textFieldStyle(.roundedBorder)
                        Button {
                            Task {
                                let code = couponInput.trimmingCharacters(in: .whitespacesAndNewlines)
                                guard !code.isEmpty else { return }
                                isCheckingCoupon = true
                                let res = await store.validateCoupon(code: code)
                                isCheckingCoupon = false
                                if let err = res.error {
                                    appliedCouponCode = nil
                                    couponDiscount = 0
                                    couponFeedback = err
                                } else {
                                    appliedCouponCode = code.uppercased()
                                    couponDiscount = res.discount
                                    couponFeedback = String(format: "Cupón aplicado (-$%.2f)", res.discount)
                                }
                            }
                        } label: {
                            if isCheckingCoupon {
                                ProgressView().tint(.white)
                            } else {
                                Text("Aplicar")
                                    .font(.caption.bold())
                            }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 9)
                        .background(JagooTheme.greenDark)
                        .foregroundColor(.white)
                        .clipShape(Capsule())
                        .disabled(isCheckingCoupon || couponInput.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                    if let fb = couponFeedback {
                        Text(fb)
                            .font(.caption.weight(.semibold))
                            .foregroundColor(appliedCouponCode != nil ? JagooTheme.greenDark : .red)
                    }
                }
                .padding(16)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 18))

                // Resumen del pedido
                VStack(spacing: 8) {
                    Text("Resumen del pedido")
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity, alignment: .leading)
                    HStack {
                        Text("Subtotal").foregroundColor(JagooTheme.textSecondary)
                        Spacer()
                        Text(String(format: "$%.2f", store.cartSubtotal))
                    }
                    HStack {
                        Text("Envío").foregroundColor(JagooTheme.textSecondary)
                        Spacer()
                        Text(String(format: "$%.2f", store.cartDeliveryFee))
                    }
                    if couponDiscount > 0 {
                        HStack {
                            Text("Cupón (\(appliedCouponCode ?? ""))").foregroundColor(JagooTheme.greenDark)
                            Spacer()
                            Text(String(format: "-$%.2f", couponDiscount)).foregroundColor(JagooTheme.greenDark)
                        }
                    }
                    Divider()
                    HStack {
                        Text("Total a pagar").font(.headline.bold())
                        Spacer()
                        Text(String(format: "$%.2f", effectiveTotal)).font(.title3.bold())
                    }
                }
                .font(.subheadline)
                .padding(16)
                .background(Color.white)
                .clipShape(RoundedRectangle(cornerRadius: 18))

                if let err = store.errorMessage {
                    Text(err)
                        .font(.footnote)
                        .foregroundColor(.red)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }

                Button {
                    Task {
                        let ok = await store.placeOrder(
                            paymentMethod: paymentMethod,
                            address: addressInput,
                            transferProofData: transferProofData,
                            prescriptionData: prescriptionData,
                            couponCode: appliedCouponCode,
                            zoneId: store.selectedZoneId,
                            ageConfirmed: store.cartHasAgeRestricted ? (EcuadorCedulaValidator.isValid(cedulaInput) && isAdultFromPicker) : false,
                            deliveryLat: locationManager.lastLocation?.coordinate.latitude,
                            deliveryLng: locationManager.lastLocation?.coordinate.longitude,
                            idPhotoData: store.cartHasAgeRestricted ? idPhotoData : nil,
                            cedula: store.cartHasAgeRestricted ? cedulaInput : nil,
                            birthDateIso: store.cartHasAgeRestricted ? birthDateIso : nil,
                            ageConsentAccepted: ageConsentAccepted
                        )
                        if ok { dismiss() }
                    }
                } label: {
                    HStack {
                        if store.isPlacingOrder {
                            ProgressView().tint(.white)
                        } else {
                            Text("Confirmar y Pedir")
                                .font(.headline)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 16)
                    .background(canSubmit ? JagooTheme.greenDark : Color.gray.opacity(0.4))
                    .foregroundColor(.white)
                    .clipShape(Capsule())
                }
                .disabled(!canSubmit || store.isPlacingOrder)
            }
            .padding(16)
        }
        .background(JagooTheme.background)
        .navigationTitle("Confirmar Pedido")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            if addressInput.isEmpty {
                addressInput = locationManager.addressText
            }
            if let restId = store.cartItems.first?.restaurantId,
               let coord = locationManager.lastLocation?.coordinate {
                Task {
                    if let res = try? await SupabaseService.shared.calculateDistanceDeliveryFee(
                        restaurantId: restId,
                        lat: coord.latitude,
                        lng: coord.longitude
                    ) {
                        distanceKm = res.distanceKm
                        distanceDeliveryFee = res.deliveryFee
                    }
                }
            }
        }
    }

    private var canSubmit: Bool {
        if store.cartHasAgeRestricted {
            if !EcuadorCedulaValidator.isValid(cedulaInput) || !isAdultFromPicker || idPhotoData == nil || !ageConsentAccepted {
                return false
            }
        }
        if store.cartRequiresPrescription && prescriptionData == nil {
            return false
        }
        if paymentMethod == "transfer" && transferProofData == nil {
            return false
        }
        return !store.cartItems.isEmpty
    }

    private func paymentOption(id: String, title: String, subtitle: String) -> some View {
        let selected = paymentMethod == id
        return Button {
            paymentMethod = id
        } label: {
            HStack(spacing: 12) {
                Image(systemName: selected ? "largecircle.fill.circle" : "circle")
                    .font(.title3)
                    .foregroundColor(selected ? JagooTheme.greenDark : .gray)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.subheadline.bold()).foregroundColor(JagooTheme.textPrimary)
                    Text(subtitle).font(.caption).foregroundColor(JagooTheme.textSecondary)
                }
                Spacer()
            }
            .padding(.vertical, 4)
        }
    }
}
