# Jagoo Client para iPhone (`ios-app/`)

Carpeta **exclusiva de la app del cliente para iPhone** (SwiftUI nativo, iOS 16+), separada de Android (`app/` y `driver/`) para que nunca se mezclen ni generen conflictos. Ambas plataformas comparten exactamente el mismo backend en **Supabase** (usuarios, negocios, catálogo, pedidos y comprobantes).

## 1. ¿Cómo compilar sin tener Mac?

Ya están configurados **dos flujos en la nube**:

- **GitHub Actions (`.github/workflows/ios-build.yml`):** cada vez que subes cambios a `ios-app/`, GitHub arranca un Mac en la nube, compila el proyecto en Xcode y deja descargable `JagooClient-unsigned.ipa` en la pestaña **Actions** del repositorio.
- **Codemagic (`codemagic.yaml`) — Recomendado para TestFlight y App Store:**
  1. Crea una cuenta en [codemagic.io](https://codemagic.io) (tiene minutos gratis en Mac al mes) y conecta tu repositorio de GitHub `juanpispablo200/Nueva-carpeta--2-`.
  2. Conecta tu cuenta de **Apple Developer** ($99 USD/año) en *Teams → Integrations → App Store Connect* con el nombre `codemagic`.
  3. Ejecuta el workflow `jagoo-ios-appstore`: compila, firma el `.ipa` oficial y lo sube automáticamente a **TestFlight**.

## 2. ¿Cómo enviársela a otra persona con iPhone (si tú no tienes iPhone)?

1. Sube la build con **Codemagic** a **TestFlight** (en App Store Connect).
2. En **App Store Connect → TestFlight**, activa un **enlace público** o agrega el correo Apple ID de la persona con iPhone.
3. Esa persona instala la app gratuita **TestFlight** desde la App Store, abre tu enlace y prueba **Jagoo** directamente en su iPhone.
4. Cuando te confirme que todo está perfecto, desde el mismo App Store Connect presionas **Enviar a revisión** para publicarla en la App Store.
