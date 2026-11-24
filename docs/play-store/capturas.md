# Especificaciones gráficas y capturas para Google Play Store

## 1. Ícono y Gráfico de funciones (Feature Graphic) — obligatorios

| Asset | Dimensiones exactas | Formato y peso máx. | Reglas y ubicación en el repo |
|---|---|---|---|
| **Ícono de la app** (1 por app) | **512 × 512 px** | PNG de 32 bits (con alfa), máx. **1 MB** | Generar desde `docs/play-store/icon-source/` siguiendo `ICONOS.md` → guardar en `docs/play-store/icon-512.png` (`app`) y `docs/play-store/icon-512-driver.png` (`driver`). |
| **Gráfico de funciones (Feature Graphic)** (1 por app) | **1024 × 500 px** | PNG o JPEG de 24 bits (sin alfa), máx. **15 MB** | Fondo degradado verde/amarillo Jagoo, logo centrado y lema corto (ej. *"Tu pedido, en tu puerta"*). Deja **15 % de margen seguro** en los bordes sin texto importante porque Play recorta esquinas. |

---

## 2. Capturas de pantalla de teléfono

- **Cantidad requerida por Play:** mínimo **2** capturas de teléfono por app (**recomendado 6–8 en `Jagoo` y 4 en `Jagoo Driver`**).
- **Tamaño y relación recomendados:** **1080 × 1920 px** (9:16 vertical). Requisitos de Google Play: lado corto ≥ 320 px, lado largo ≤ 3840 px, relación máxima 2:1, formato PNG o JPEG de 24 bits.
- **Idioma y datos:** español, usando un emulador o teléfono real con datos de prueba realistas (sin teléfonos, direcciones ni correos personales reales).

### Jagoo — App Cliente (`com.jagoo.app`)

| # | Pantalla | Qué debe verse |
|---:|---|---|
| 1 | **Inicio (`HomeScreen`)** | Banner real de promociones, los 4 tipos de negocio (restaurantes, tiendas, farmacias, licorerías) y negocios locales. |
| 2 | **Detalle de negocio (`RestaurantDetailScreen`)** | Portada, menú con platos, buscador interno y precios claros. |
| 3 | **Carrito (`CartScreen`)** | Productos, descuento por promoción aplicado, subtotal/envío y opción de pedir por WhatsApp. |
| 4 | **Confirmar pedido (`CheckoutScreen`)** | Dirección, zona, solo **Efectivo** (con "¿con cuánto pagas?") y **Transferencia bancaria** (más aviso +18 si es licorería). |
| 5 | **Instrucciones de transferencia (`PaymentInstructionsScreen`)** | Datos bancarios, plazo de 30 min y carga de comprobante. |
| 6 | **Seguimiento en vivo (`OrderTrackingScreen` + `MapaTrackingScreen`)** | Línea de tiempo del estado y mapa con la ubicación del repartidor en camino. |
| 7 | **Historial (`OrderHistoryScreen`)** | Pedidos anteriores con botón "Volver a Pedir". |
| 8 | **Perfil (`ProfileScreen`)** | Datos de cuenta, direcciones y botón "Eliminar mi cuenta". |

### Jagoo Driver (`com.jagoo.driver`)

| # | Pantalla | Qué debe verse |
|---:|---|---|
| 1 | **Inicio Driver (`DriverRepartidorScreen`)** | Switch "Disponible", entregas activas y ofertas disponibles con zona y ganancia. |
| 2 | **Detalle de entrega (`DriverDetalleScreen`)** | Dirección de entrega, productos, cobro en efectivo/cambio y botón "Mapa". |
| 3 | **Notificación de ubicación** | Captura mostrando la notificación persistente del servicio en primer plano durante la entrega activa. |
| 4 | **Ganancias (`DriverGananciasScreen`)** | Filtros (Hoy/Semana/Mes/Total), tarjeta resumen e historial de entregas. |

## 3. Video obligatorio para revisión de Google (Jagoo Driver)
- Graba un **video corto (15–30 s)** en teléfono/emulador mostrando: repartidor disponible → acepta pedido → aparece la notificación persistente de ubicación en primer plano → seguimiento activo → entrega completada y desaparición de la notificación. Súbelo en Play Console en la declaración de **Servicio en primer plano (`location`)** (puedes alojarlo en YouTube como no listado).
- Entrega credenciales de prueba (1 cliente y 1 repartidor) en Play Console → **Acceso a la app**.

## 4. Qué evitar
- Datos reales de clientes, correos, cédulas o teléfonos reales.
- Productos con receta médica o alcohol sin la casilla/aviso de verificación de edad visible.
- Marcos de teléfonos de terceros con marcas registradas o texto cortado en los bordes.
