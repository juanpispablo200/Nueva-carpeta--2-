# Auditoría de preparación — Fase 5 (Google Play Store)

**Estado global estimado: ~82 % listo para publicación** (código, base de datos, seguridad, accesibilidad, textos base e íconos/feature graphics terminados; falta infraestructura/credenciales del propietario, capturas en teléfono y pruebas finales).

> **Nota sobre `app.json` / `eas.json`:** Jagoo es un proyecto **Android nativo en Kotlin + Jetpack Compose** compilado con **Gradle** (no usa Expo ni React Native), por lo que no utiliza `app.json` ni `eas.json`. Toda la configuración equivalente vive en `app/build.gradle.kts`, `driver/build.gradle.kts`, `app/src/main/AndroidManifest.xml` y `driver/src/main/AndroidManifest.xml`.

---

## 1. Avance por área (qué falta y por qué)

| Área | Avance | Qué está listo | Qué falta y por qué |
|---|---:|---|---|
| **Base de datos y seguridad (Supabase)** | **85 %** | Migraciones `00`–`25` y scripts `supabase/deploy/00`–`05`; RLS endurecida; suite PGlite `151/151` + `pagos.mjs` en verde; retención automática (`23`). | Ejecutar `05_promociones.sql` (y verificar `00`–`04`, `vault_secret`, `pg_cron` y despliegue de las 5 Edge Functions) en el proyecto Supabase real (`tjgavwygdotetoatitju`). |
| **App Cliente (`com.jagoo.app`)** | **85 %** | `applicationId = com.jagoo.app`, `versionCode = 2`, `versionName = "1.1.0"`, `compileSdk/targetSdk = 35`, `minSdk = 26`, R8 + `shrinkResources`, TalkBack 100 % auditado, permisos mínimos (`INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`). | Falta `keystore.properties` + `.jks` de release, `app/google-services.json` (FCM/Crashlytics), `web.base.url` en `local.properties` y generar el `.aab` con `.\gradlew.bat :app:bundleRelease`. |
| **App Driver (`com.jagoo.driver`)** | **85 %** | `applicationId = com.jagoo.driver`, `versionCode = 2`, `versionName = "1.1.0"`, `compileSdk/targetSdk = 35`, `minSdk = 26`, R8 + `shrinkResources`, TalkBack 100 % auditado, permisos mínimos sin `ACCESS_BACKGROUND_LOCATION` (`FOREGROUND_SERVICE_LOCATION` solo en entrega activa). | Falta `keystore.driver.properties` + `.jks`, `driver/google-services.json` y generar el `.aab` con `.\gradlew.bat :driver:bundleRelease`. |
| **Panel web y páginas legales** | **80 %** | Panel Admin (incl. Promociones), Panel Negocio, `/privacy`, `/terms`, `/delete-account`, `/email-confirmado`, `/reset-password`; `web/vercel.json` configurado; HTML estáticos en `docs/play-store/legal/`. | Desplegar `web/` en hosting HTTPS público, configurar `VITE_SUPPORT_EMAIL` real, completar `[REVISAR]` legales (razón social, RUC, revisión jurídica de alcohol/medicamentos) y registrar Redirect URLs en Supabase Auth. |
| **Assets de Play Store** | **65 %** | `icon-512.png`, `icon-512-driver.png` (`512×512`), `feature-graphic-app.png`, `feature-graphic-driver.png` (`1024×500`), guías `ICONOS.md`, `capturas.md`, fichas en español, Data Safety e IARC. | Tomar capturas reales en teléfono/emulador y grabar video corto de ubicación en primer plano (Driver). |
| **Play Console y QA en dispositivo** | **15 %** | Documentos guía listos (`seguridad-de-datos.md`, `clasificacion-de-contenido.md`, `ficha-jagoo-cliente.md`). | Cuenta de Google Play Console verificada, prueba cerrada (12 testers × 14 días si la cuenta personal es nueva) y pruebas E2E en teléfono real. |

---

## 2. Configuración Android equivalente a `app.json` / `eas.json`

### Identificadores, versiones y SDK (`app/build.gradle.kts` y `driver/build.gradle.kts`)
- **App Cliente:** `applicationId = "com.jagoo.app"`, `versionCode = 2`, `versionName = "1.1.0"`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`.
- **App Driver:** `applicationId = "com.jagoo.driver"`, `versionCode = 2`, `versionName = "1.1.0"`, `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`.
- *(Si ya subiste una compilación previa a Play Console con `versionCode = 2`, incrementa `versionCode` a `3` antes de generar el siguiente `.aab`).*

### Permisos mínimos declarados
- **`app/src/main/AndroidManifest.xml`:** únicamente `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (usa el selector del sistema `GetContent` para comprobantes, sin permisos de almacenamiento ni ubicación).
- **`driver/src/main/AndroidManifest.xml`:** `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS`, `VIBRATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` (sin `ACCESS_BACKGROUND_LOCATION`).

### Perfil de producción con AAB (nunca APK para Play Store)
Ambos módulos configuran `buildTypes.release` con `isMinifyEnabled = true`, `isShrinkResources = true`, reglas R8 (`proguard-rules.pro`) y firma automática desde `keystore.properties` / `keystore.driver.properties`. Comando para generar los **Android App Bundles (`.aab`)**:

```powershell
.\gradlew.bat :app:bundleRelease :driver:bundleRelease
```

Salidas esperadas:
- `app/build/outputs/bundle/release/app-release.aab`
- `driver/build/outputs/bundle/release/driver-release.aab`

---

## 3. Hosting del panel web (opción más barata y estable)

### Recomendación: **Vercel (Plan Hobby — \$0/mes)**
- **Por qué:** el repositorio ya incluye `web/vercel.json` listo con `rewrites` SPA (`/privacy`, `/terms`, `/delete-account`, `/admin/*`, `/restaurant/*`) y cabeceras de seguridad (`X-Frame-Options: DENY`, `nosniff`, caché inmutable de assets). Incluye SSL automático, CDN global y **0 costo fijo** para tráfico inicial y moderado.
- **Alternativa equivalente (\$0/mes, ancho de banda ilimitado):** **Cloudflare Pages** (conectar el repo, Root Directory `web`, Build command `npm run build`, Output `dist`, y agregar `_redirects` con `/* /index.html 200`).

### Pasos para desplegar en Vercel
1. Sube tus últimos commits a GitHub (`git push origin master`).
2. Entra a [vercel.com](https://vercel.com) → **Add New → Project** → importa el repositorio.
3. En **Root Directory** selecciona `web` (Framework Preset: **Vite**).
4. En **Environment Variables** agrega:
   - `VITE_SUPABASE_URL` = URL de tu proyecto Supabase
   - `VITE_SUPABASE_ANON_KEY` = clave `anon` pública de Supabase
   - `VITE_SUPPORT_EMAIL` = tu correo real de soporte/privacidad (reemplaza el placeholder)
5. Haz clic en **Deploy** y obtén tu URL HTTPS (ej. `https://jagoo.vercel.app` o tu dominio propio).
6. Actualiza **Supabase → Authentication → URL Configuration**:
   - **Site URL:** `https://tu-dominio.vercel.app`
   - **Redirect URLs:** `https://tu-dominio.vercel.app/email-confirmado` y `https://tu-dominio.vercel.app/reset-password`
7. Agrega `web.base.url=https://tu-dominio.vercel.app` en `local.properties` antes de compilar los `.aab` para activar los enlaces legales dentro de la app.

*(Si prefieres alojar solo los documentos legales sin el panel React, sube los archivos de `docs/play-store/legal/` a cualquier hosting estático HTTPS).*

---

## 4. Checklist final (acciones que dependen de ti)

- [ ] **1. Keystores de firma (guardar copia segura fuera del repo):**
  - Genera `jagoo-release.jks` y crea `keystore.properties` (según `keystore.properties.example`).
  - Genera `jagoo-driver-release.jks` y crea `keystore.driver.properties` (según `keystore.driver.properties.example`).
  - Obtén el **SHA-1** de cada `.jks` (`keytool -list -v ...`) y regístralo en **Google Cloud Console** (restricción de `maps.api.key`) y **Firebase Console** (`google-services.json` en `app/` y `driver/`).
- [ ] **2. Base de datos y Edge Functions en Supabase:**
  - Ejecuta `supabase/deploy/05_promociones.sql` en el **SQL Editor** de Supabase (y verifica que `00`–`04`, `vault_secret` y las 5 Edge Functions descritas en `docs/DESPLIEGUE_FASE1.md` estén aplicados).
- [ ] **3. Despliegue web y `local.properties`:**
  - Publica `web/` en Vercel (o Cloudflare Pages), configura `VITE_SUPPORT_EMAIL` y pon `web.base.url` en `local.properties`.
- [ ] **4. Revisión legal de textos:**
  - Completa los campos `[REVISAR]` en `web/src/pages/TermsPage.tsx` y `docs/play-store/legal/terminos.html` (razón social, RUC, domicilio, reglas de alcohol y medicamentos de venta libre).
- [ ] **5. Capturas y video en dispositivo:**
  - Toma las capturas limpias (`docs/play-store/capturas.md`) y graba el video corto del servicio de ubicación en primer plano de Jagoo Driver. *(Los íconos `icon-512.png`, `icon-512-driver.png` y los `feature-graphic-*.png` ya están listos en `docs/play-store/`).*
- [ ] **6. Cuenta y formularios en Google Play Console:**
  - Crea la ficha de `com.jagoo.app` y `com.jagoo.driver` con los textos de `ficha-jagoo-cliente.md`.
  - Completa Data Safety (`seguridad-de-datos.md`), IARC (`clasificacion-de-contenido.md`), declaración de servicio en primer plano (Driver) y credenciales de prueba (cliente + repartidor).
  - Si tu cuenta personal es nueva, ejecuta la prueba cerrada requerida (12 testers durante 14 días).
- [ ] **7. Compilación `.aab` y pruebas en teléfono físico:**
  - Ejecuta `.\gradlew.bat :app:bundleRelease :driver:bundleRelease`.
  - Prueba en teléfono real: registro + confirmación de correo, catálogo con promociones, carrito/WhatsApp, checkout efectivo y transferencia (comprobante), verificación de edad en licorerías, flujo completo del repartidor (ubicación GPS activa + cédula) y lectura básica con TalkBack activado.
