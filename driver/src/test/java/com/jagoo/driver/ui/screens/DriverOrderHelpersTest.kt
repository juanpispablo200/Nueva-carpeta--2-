package com.jagoo.driver.ui.screens

import com.jagoo.driver.data.remote.DriverOrderDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriverOrderHelpersTest {

    @Test
    fun `statusLabel traduce todos los estados del pedido al espanol`() {
        assertEquals("Pendiente", statusLabel("pending"))
        assertEquals("Aceptado", statusLabel("accepted"))
        assertEquals("En preparación", statusLabel("preparing"))
        assertEquals("Listo para recoger", statusLabel("ready"))
        assertEquals("Recogido", statusLabel("picked_up"))
        assertEquals("En camino", statusLabel("on_the_way"))
        assertEquals("Entregado", statusLabel("delivered"))
        assertEquals("Cancelado", statusLabel("cancelled"))
    }

    @Test
    fun `nextAction sigue la maquina de estados de entrega correctamente`() {
        assertEquals("picked_up", nextAction("ready").first)
        assertEquals("on_the_way", nextAction("picked_up").first)
        assertEquals("delivered", nextAction("on_the_way").first)
        assertNull(nextAction("delivered").first)
        assertNull(nextAction("cancelled").first)
    }

    @Test
    fun `businessTypeLabel identifica las 4 verticales de Jagoo`() {
        assertEquals("🛒 Tienda", businessTypeLabel("tienda"))
        assertEquals("💊 Medicamentos", businessTypeLabel("farmacia"))
        assertEquals("🍷 Licorería", businessTypeLabel("licoreria"))
        assertEquals("🍽️ Restaurante", businessTypeLabel("restaurante"))
    }

    @Test
    fun `gananciaTexto muestra tarifa exacta de envio o texto por definir`() {
        val conTarifa = DriverOrderDto(id = "1", restaurantName = "Local", driverAmount = 2.50)
        val sinTarifa = DriverOrderDto(id = "2", restaurantName = "Local", driverAmount = null)
        assertEquals("Envío $2.50", gananciaTexto(conTarifa))
        assertEquals("Envío por definir", gananciaTexto(sinTarifa))
    }
}
