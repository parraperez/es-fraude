package com.esfraude.app.analyzer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FraudAnalyzerTest {

    private fun p(msg: String) = FraudAnalyzer.analyze(msg).also {
        println("${it.probability}% ${it.level} | $msg")
        it.signals.forEach { s -> println("    ${s.weight}  ${s.description}") }
    }

    @Test fun bancoPhishingConDominioFalso() {
        val r = p("BBVA: Su cuenta ha sido bloqueada por actividad inusual. Ingrese a https://bbva-seguridad.xyz para verificar sus datos.")
        assertEquals(RiskLevel.MUY_ALTO, r.level)
        assertTrue(r.categories.contains("Banco / pagos"))
    }

    @Test fun operadorPremioConAcortador() {
        val r = p("MOVISTAR: ¡¡Felicidades!! Has ganado un iPhone 16. Reclama tu premio antes de 24 horas en bit.ly/3xYz12")
        assertTrue(r.probability >= 75)
        assertTrue(r.categories.contains("Operador telefónico"))
    }

    @Test fun internetFacturaVencida() {
        val r = p("Estimado cliente, su servicio de internet será suspendido por factura vencida. Regularice hoy mismo llamando al 5512345678")
        assertTrue(r.probability >= 60)
        assertTrue(r.categories.contains("Proveedor de internet"))
    }

    @Test fun paqueteRetenido() {
        val r = p("Correos: su paquete está retenido en aduana. Pague la tasa de envío de 1,99 EUR en http://correos-envios.top/pago")
        assertTrue(r.probability >= 75)
    }

    @Test fun estafaFamiliar() {
        val r = p("Hola mamá, cambié de número, guarda este. Necesito que me transfieras 500 pesos urgente, luego te explico")
        assertTrue(r.probability >= 75)
        assertTrue(r.categories.contains("Suplantación de familiar"))
    }

    @Test fun pedidoDeCodigoPorWhatsapp() {
        val r = p("Hola, te envié un código por error por SMS, ¿me lo puedes reenviar? Es urgente")
        assertTrue(r.probability >= 50)
    }

    @Test fun dominioConNumeros() {
        val r = p("Tu cuenta de PayPal fue limitada. Ingresa en https://paypa1.com/login para confirmar tus datos")
        assertEquals(RiskLevel.MUY_ALTO, r.level)
    }

    @Test fun portuguesPix() {
        val r = p("Itaú: sua conta foi bloqueada por atividade suspeita. Acesse http://itau-desbloqueio.online e informe sua senha")
        assertEquals(RiskLevel.MUY_ALTO, r.level)
    }

    @Test fun otpLegitimoEsBajo() {
        val r = p("Tu código de verificación de Bancolombia es 482913. No lo compartas con nadie.")
        assertEquals(RiskLevel.BAJO, r.level)
    }

    @Test fun facturaLegitimaEsBaja() {
        val r = p("Movistar: Tu factura de diciembre por \$25.000 ya está disponible. Consúltala en la app Mi Movistar.")
        assertTrue(r.probability < 25)
    }

    @Test fun mensajeNormalEsBajo() {
        val r = p("Hola! Nos vemos mañana a las 8 en el café de siempre?")
        assertEquals(RiskLevel.BAJO, r.level)
    }

    @Test fun correoNoEsEnlace() {
        assertTrue(FraudAnalyzer.extractUrls("escríbeme a juan@gmail.com").isEmpty())
    }

    @Test fun dominioRegistrable() {
        assertEquals("bbva", FraudAnalyzer.registrableLabel("www.bbva.com.mx"))
        assertEquals("seguridad-bbva", FraudAnalyzer.registrableLabel("login.seguridad-bbva.xyz"))
    }

    @Test fun vacio() {
        assertEquals(0, FraudAnalyzer.analyze("   ").probability)
    }
}
