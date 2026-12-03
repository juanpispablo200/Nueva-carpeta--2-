# Jagoo — Ecosistema de Delivery Multi-Vertical

**Jagoo** es una plataforma completa de entregas a domicilio multi-vertical (**Restaurantes, Tiendas/Supermercados, Farmacias y Licorerías**) compuesta por apps móviles nativas, portal web de administración y comercios, y backend en **Supabase** (PostgreSQL, Auth, Realtime, Storage y Edge Functions).

---

## Arquitectura del Monorepo

```text
├── app/            # App Android Cliente (Kotlin + Jetpack Compose + Material 3 + Room + Supabase)
├── driver/         # App Android Repartidor "Jagoo Rider" (Kotlin + Compose + Google Maps + GPS)
├── ios-app/        # App iPhone Cliente nativa (SwiftUI + Keychain + Supabase REST)
├── web/            # Portal Web Admin y 4 verticales de Comercio (React + Vite + Tailwind + Vercel)
└── supabase/       # Migraciones SQL, políticas RLS, RPCs y Edge Functions
```

---

## Módulos y Funcionalidades

1. **Android Cliente (`:app`)**: Registro/login con roles aislados, catálogo multi-vertical, favoritos, personalización de platos con extras persistidos, carrito de negocio único, cupones y promociones, pagos en efectivo y transferencia con comprobante, verificación +18/receta, seguimiento en tiempo real, historial y direcciones.
2. **Jagoo Rider (`:driver`)**: Acceso exclusivo para repartidores creados por el administrador, disponibilidad en línea/fuera de línea, asignación y gestión de pedidos con mapa en vivo de Google Maps, reintento automático ante red lenta, liquidaciones y ganancias.
3. **Portal Web (`web/`)**: Desplegado en Vercel (`https://jagoo-app.vercel.app`). Incluye Panel Super Admin (negocios, repartidores, pedidos, liquidaciones, cupones, reportes, auditoría) y 4 paneles especializados por vertical:
   - **Restaurante**: Kanban de pedidos, menú y horarios automáticos.
   - **Licorería**: Verificación obligatoria de cédula (+18) y modo Ley Seca.
   - **Farmacia**: Control de stock bajo, etiqueta de receta médica y disponibilidad rápida.
   - **Tienda / Supermercado**: Cola de pedidos con stepper de armado, pasillo y checklist de bolsa.
4. **iPhone Cliente (`ios-app/`)**: App nativa SwiftUI con sesión en Keychain, refresh automático de JWT, recuperación y eliminación de cuenta, cupones y datos bancarios dinámicos.
5. **Backend (`supabase/`)**: PostgreSQL con RLS estricto por rol, RPCs transaccionales (`create_order`, `accept_order_for_delivery`, `check_coupon`), Storage seguro y Edge Functions para notificaciones push FCM y gestión de usuarios.

---

## Requisitos y Compilación

- **Android (`:app` y `:driver`)**: Android Studio + JDK 17 + Android SDK 34 (`minSdk = 26`). Configurar `local.properties` con `supabase.url`, `supabase.anon.key`, `maps.api.key` y `web.base.url`.
  ```bash
  ./gradlew :app:assembleDebug :driver:assembleDebug
  ./gradlew :app:testDebugUnitTest :driver:testDebugUnitTest
  ```
- **Portal Web (`web/`)**: Node.js 18+ y variables `VITE_SUPABASE_URL` / `VITE_SUPABASE_ANON_KEY`.
  ```bash
  cd web && npm install && npm run build
  ```
- **iOS (`ios-app/`)**: Xcode 15+ en macOS con `Info.plist` configurado.
