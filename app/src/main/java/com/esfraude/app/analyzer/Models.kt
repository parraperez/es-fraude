package com.esfraude.app.analyzer

enum class RiskLevel(val label: String) {
    BAJO("Riesgo bajo"),
    MEDIO("Riesgo medio"),
    ALTO("Riesgo alto"),
    MUY_ALTO("Riesgo muy alto"),
}

enum class Category(val label: String) {
    BANCO("Banco / pagos"),
    OPERADOR("Operador telefónico"),
    INTERNET("Proveedor de internet"),
    SERVICIOS("Servicios digitales"),
    PAQUETERIA("Paquetería"),
    GOBIERNO("Gobierno / impuestos"),
    PREMIOS("Premios / sorteos"),
    INVERSION("Inversiones"),
    FAMILIAR("Suplantación de familiar"),
}

enum class SignalKind { RISK, INFO, POSITIVE }

/** Una señal detectada. [weight] > 0 aumenta el riesgo; < 0 lo reduce. */
data class Signal(val description: String, val weight: Double, val kind: SignalKind = SignalKind.RISK)

data class AnalysisResult(
    /** Probabilidad estimada de fraude, 0–100. */
    val probability: Int,
    val level: RiskLevel,
    val signals: List<Signal>,
    val categories: List<String>,
    val urls: List<String>,
    val recommendations: List<String>,
)
