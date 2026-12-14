package com.esfraude.app.analyzer

import java.text.Normalizer

/**
 * Motor de análisis 100 % local (sin internet) que estima la probabilidad de que
 * un mensaje (SMS, WhatsApp, correo) sea phishing o fraude.
 *
 * Funciona con reglas ponderadas: cada señal sospechosa aporta un peso entre 0 y 1
 * y se combinan con un "O ruidoso" (noisy-OR):  P = 1 - (1 - prior) · Π(1 - peso).
 * Las señales tranquilizadoras (p. ej. "nunca te pediremos tu clave") reducen el resultado.
 *
 * Es una estimación, no una certeza: un mensaje legítimo puede puntuar alto y un
 * fraude nuevo puede pasar desapercibido.
 */
object FraudAnalyzer {

    private const val PRIOR = 0.04

    // ---------------------------------------------------------------- utilidades

    /** Minúsculas y sin tildes, para comparar "contraseña" == "contrasena". */
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    private fun rx(vararg patterns: String): Regex =
        Regex("\\b(?:" + patterns.joinToString("|") + ")")

    // ---------------------------------------------------------------- entidades

    private class Brand(val name: String, val category: Category, val text: Regex, val domainTokens: List<String>)

    private fun brand(name: String, category: Category, pattern: String, vararg tokens: String) =
        Brand(name, category, Regex("\\b(?:$pattern)\\b"), tokens.toList())

    private val brands = listOf(
        // Bancos y billeteras
        brand("BBVA", Category.BANCO, "bbva", "bbva"),
        brand("Santander", Category.BANCO, "santander", "santander"),
        brand("Bancolombia", Category.BANCO, "bancolombia", "bancolombia"),
        brand("Davivienda", Category.BANCO, "davivienda|daviplata", "davivienda", "daviplata"),
        brand("Banorte", Category.BANCO, "banorte", "banorte"),
        brand("Banamex", Category.BANCO, "citibanamex|banamex", "banamex", "citibanamex"),
        brand("BanCoppel", Category.BANCO, "bancoppel|coppel", "bancoppel", "coppel"),
        brand("HSBC", Category.BANCO, "hsbc", "hsbc"),
        brand("Scotiabank", Category.BANCO, "scotiabank", "scotiabank"),
        brand("Itaú", Category.BANCO, "itau", "itau"),
        brand("Bradesco", Category.BANCO, "bradesco", "bradesco"),
        brand("Nubank", Category.BANCO, "nubank|nu bank", "nubank"),
        brand("Caixa", Category.BANCO, "caixa|caixabank", "caixa", "caixabank"),
        brand("Banco do Brasil", Category.BANCO, "banco do brasil", "bancodobrasil"),
        brand("Interbank", Category.BANCO, "interbank", "interbank"),
        brand("BCP", Category.BANCO, "bcp|banco de credito", "viabcp"),
        brand("BancoEstado", Category.BANCO, "bancoestado|banco estado", "bancoestado"),
        brand("Banco de Chile", Category.BANCO, "banco de chile", "bancochile"),
        brand("Banco Nación", Category.BANCO, "banco nacion", "bna"),
        brand("Galicia", Category.BANCO, "banco galicia", "galicia"),
        brand("Banco Pichincha", Category.BANCO, "pichincha", "pichincha"),
        brand("Bankinter", Category.BANCO, "bankinter", "bankinter"),
        brand("Sabadell", Category.BANCO, "sabadell", "sabadell"),
        brand("Banreservas", Category.BANCO, "banreservas", "banreservas"),
        brand("Banesco", Category.BANCO, "banesco", "banesco"),
        brand("Nequi", Category.BANCO, "nequi", "nequi"),
        brand("Yape", Category.BANCO, "yape", "yape"),
        brand("Mercado Pago", Category.BANCO, "mercado ?pago", "mercadopago"),
        brand("PayPal", Category.BANCO, "paypal", "paypal"),
        brand("Banco (genérico)", Category.BANCO, "banco|bancaria|bancario|tarjeta de (?:credito|debito)|cartao de credito", "banco"),
        // Operadores telefónicos
        brand("Movistar", Category.OPERADOR, "movistar|telefonica", "movistar", "telefonica"),
        brand("Claro", Category.OPERADOR, "claro", "claro"),
        brand("Telcel", Category.OPERADOR, "telcel", "telcel"),
        brand("Entel", Category.OPERADOR, "entel", "entel"),
        brand("Tigo", Category.OPERADOR, "tigo", "tigo"),
        brand("Vodafone", Category.OPERADOR, "vodafone", "vodafone"),
        brand("Orange", Category.OPERADOR, "orange", "orange"),
        brand("AT&T", Category.OPERADOR, "at&t|att", "att"),
        brand("WOM", Category.OPERADOR, "wom", "wom"),
        brand("Bitel", Category.OPERADOR, "bitel", "bitel"),
        brand("Digitel", Category.OPERADOR, "digitel", "digitel"),
        brand("TIM", Category.OPERADOR, "tim", "tim"),
        brand("Yoigo", Category.OPERADOR, "yoigo|masmovil|jazztel", "yoigo", "masmovil", "jazztel"),
        brand("Operador (genérico)", Category.OPERADOR, "operador(?:a)?|linea movil|tu linea|su linea|chip|sim|portabilidad|recarga|saldo de (?:tu|su) linea", "recarga"),
        // Proveedores de internet / servicios digitales
        brand("Izzi", Category.INTERNET, "izzi", "izzi"),
        brand("Totalplay", Category.INTERNET, "totalplay", "totalplay"),
        brand("Megacable", Category.INTERNET, "megacable", "megacable"),
        brand("Internet (genérico)", Category.INTERNET, "internet|fibra optica|router|modem|wifi|proveedor de servicio", "fibra"),
        brand("Netflix", Category.SERVICIOS, "netflix", "netflix"),
        brand("Amazon", Category.SERVICIOS, "amazon", "amazon"),
        brand("Apple", Category.SERVICIOS, "apple|icloud|apple id", "apple", "icloud"),
        brand("Google", Category.SERVICIOS, "google|gmail", "google", "gmail"),
        brand("Microsoft", Category.SERVICIOS, "microsoft|outlook|hotmail|office 365", "microsoft", "outlook", "office365"),
        brand("WhatsApp", Category.SERVICIOS, "whatsapp", "whatsapp"),
        brand("Facebook/Instagram", Category.SERVICIOS, "facebook|instagram|meta", "facebook", "instagram"),
        brand("Mercado Libre", Category.SERVICIOS, "mercado ?libre|mercado ?livre", "mercadolibre", "mercadolivre"),
        brand("Spotify", Category.SERVICIOS, "spotify", "spotify"),
        brand("Disney+", Category.SERVICIOS, "disney", "disney"),
        // Paquetería
        brand("Correos", Category.PAQUETERIA, "correos|correios|correo argentino", "correos", "correios"),
        brand("DHL", Category.PAQUETERIA, "dhl", "dhl"),
        brand("FedEx", Category.PAQUETERIA, "fedex", "fedex"),
        brand("Estafeta", Category.PAQUETERIA, "estafeta", "estafeta"),
        brand("Servientrega", Category.PAQUETERIA, "servientrega", "servientrega"),
        brand("Chilexpress", Category.PAQUETERIA, "chilexpress", "chilexpress"),
        brand("Olva", Category.PAQUETERIA, "olva", "olva"),
        brand("Andreani", Category.PAQUETERIA, "andreani", "andreani"),
        brand("SEUR/GLS/MRW", Category.PAQUETERIA, "seur|gls|mrw|usps", "seur", "usps"),
        // Gobierno / impuestos
        brand("Gobierno / impuestos", Category.GOBIERNO, "sat|dian|sunat|afip|arca|hacienda|agencia tributaria|receita federal|irs|seguro social|imss", "hacienda", "agenciatributaria"),
    )

    // ---------------------------------------------------------------- reglas de texto

    private class Rule(val description: String, val weight: Double, val regex: Regex, val category: Category? = null)

    private val urgency = Rule(
        "Crea urgencia o presión de tiempo (\"urgente\", \"en 24 horas\", \"último aviso\")", 0.25,
        rx(
            "urgente", "urgencia", "inmediat", "de inmediato", "hoy mismo", "ultimo aviso", "ultima notificacion",
            "\\d+ ?(?:horas|hrs|h)\\b", "expira", "caduca", "vence hoy", "antes de que", "evit[ae]r? (?:el |la |su |tu )?(?:bloqueo|suspension|cancelacion|cierre|corte)",
            "imediat", "ultimo aviso", "urgent", "immediately", "within \\d+ hours", "o mais rapido"
        )
    )

    private val accountThreat = Rule(
        "Amenaza con bloquear, suspender o cancelar tu cuenta, tarjeta o servicio", 0.30,
        rx(
            "(?:cuenta|tarjeta|linea|servicio|usuario|conta|cartao|linha|account|card)\\s+(?:\\S+\\s+){0,4}(?:bloquead|suspendid|desactivad|restringid|cancelad|inhabilitad|congelad|retenid|limitad|locked|suspended)",
            "(?:sera|ha sido|fue|esta|foi|sera) (?:bloquead|suspendid|desactivad|cancelad|restringid|limitad)",
            "acceso no autorizado", "actividad (?:inusual|sospechosa|irregular)", "movimientos? (?:inusual|sospechos|no reconocid)",
            "compra no reconocida", "cargo no reconocido", "transaccion (?:sospechosa|no reconocida|inusual)",
            "inicio de sesion (?:inusual|sospechoso)", "atividade suspeita", "compra suspeita", "unusual activity", "suspicious activity"
        )
    )

    private const val CREDENTIAL = "(?:claves?|contrasenas?|pin\\b|cvv|cvc|codigos? (?:de )?(?:seguridad|verificacion|confirmacion|acceso|sms|otp|recibido)|el codigo|otp\\b|token|numero de (?:tu |su )?tarjeta|datos de (?:tu |su )?tarjeta|fecha de (?:vencimiento|caducidad)|datos (?:bancarios|personales|de acceso)|(?:tus|sus) datos|usuario y clave|senhas?|codigo de verificacao|password|credenciales|nip\\b|dni|cedula|documento de identidad)"

    private val credentialMention = Rule(
        "Menciona claves, códigos o datos sensibles", 0.15, rx(CREDENTIAL)
    )

    private val credentialRequest = Rule(
        "Te pide ingresar, confirmar o enviar claves, códigos o datos personales", 0.50,
        Regex(
            "\\b(?:ingres|introduc|confirm|actualiz|envi|enve|mand|proporcion|valid|verific|digit|inform|respond|compart|facilit|indic|reactiv|regulariz|atualiz|enter|update|verify|send|provide)\\w*[^.\\n]{0,60}?$CREDENTIAL"
        )
    )

    private val prizeStrong = Rule(
        "Promete premios, sorteos o ganancias inesperadas", 0.40,
        rx(
            "(?:has|ha|haz) ganado", "ganaste", "ganador", "premio", "sorteo", "felicidades", "felicitaciones",
            "(?:has|ha) sido (?:seleccionad|elegid)", "fuiste (?:seleccionad|elegid)", "reclam[ae]r? (?:tu|su) (?:premio|regalo|bono|recompensa)",
            "parabens", "voce ganhou", "foi sorteado", "you (?:have )?won", "congratulations", "winner"
        )
    )

    private val prizeMild = Rule(
        "Ofrece regalos, bonos o algo gratis", 0.12, rx("gratis", "regalo", "bono\\b", "obsequio", "recompensa", "free gift", "brinde")
    )

    private val refund = Rule(
        "Habla de reembolsos, devoluciones o dinero a tu favor", 0.30,
        rx(
            "reembolso", "devolucion de (?:impuestos|dinero|saldo|cobro)", "transferencia (?:pendiente|retenida)", "deposito (?:pendiente|retenido)",
            "saldo a (?:tu|su) favor", "dinero (?:pendiente|retenido)", "restituicao", "estorno", "refund"
        )
    )

    private val debt = Rule(
        "Reclama un pago pendiente, deuda, multa o factura vencida", 0.30,
        rx(
            "pago pendiente", "deuda", "adeudo", "factura (?:vencida|pendiente|impaga|no pagada)", "multa", "embargo",
            "corte (?:del|de su|de tu) servicio", "suspension del servicio", "regularic[ae]", "regulariza", "fatura (?:vencida|em aberto|pendente)",
            "divida", "cobranza", "proceso judicial", "orden de captura", "overdue"
        )
    )

    private val delivery = Rule(
        "Usa el gancho de un paquete o envío retenido", 0.30,
        rx(
            "paquete", "envio (?:retenido|pendiente|en espera|detenido)", "entrega (?:fallida|pendiente|no realizada)", "no (?:pudimos|se pudo) entregar",
            "aduana", "tasa de (?:envio|aduana|importacion)", "gastos de envio", "encomenda", "pacote", "parcel", "package (?:is )?(?:on hold|pending)"
        ), Category.PAQUETERIA
    )

    private val familyScam = Rule(
        "Patrón de estafa \"cambié de número\" (suplantación de familiar o conocido)", 0.45,
        rx(
            "(?:cambie|cambio|nuevo|otro) (?:de )?(?:numero|celular|telefono|cel)", "este es mi (?:nuevo )?numero", "guarda (?:este|mi) (?:nuevo )?numero",
            "se me (?:cayo|rompio|mojo|perdio) el (?:celular|telefono|cel)", "troquei (?:de )?numero", "meu novo numero", "new (?:phone )?number"
        ), Category.FAMILIAR
    )

    private val moneyRequest = Rule(
        "Pide dinero, una transferencia o un depósito", 0.30,
        rx(
            "(?:necesito|ocupo|me puedes|me podrias|puedes|podrias|favor)\\s+(?:\\S+\\s+){0,3}(?:prest|transf|deposit|pag|mand|envi|yapea|pix)",
            "hazme (?:una )?transferencia", "haz (?:un|el) deposito", "deposita", "transfiere", "me empresta", "faz um pix", "manda (?:um )?pix"
        )
    )

    private val codeForward = Rule(
        "Te pide reenviar un código que te llegó por SMS (robo de cuenta de WhatsApp o banco)", 0.55,
        rx(
            "te (?:envie|mande|llego|ha llegado|va a llegar|llegara) (?:un|el) codigo", "(?:por error|sin querer)[^.\\n]{0,40}codigo",
            "codigo[^.\\n]{0,60}(?:me lo (?:puedes|podrias|pasas|mandas|reenvias)|reenvi|pasarmelo|mandarmelo|enviarmelo)",
            "(?:reenvi|pasa|pasame|mandame|enviame|dime|dicta)\\w* (?:\\S+ ){0,3}(?:el|ese|los) (?:codigo|numeros)", "codigo de \\d digitos"
        )
    )

    private val clickCta = Rule(
        "Te insiste en hacer clic o entrar a un enlace", 0.20,
        rx(
            "(?:haz|haga|da|de|dale|hace) (?:clic|click)", "clic aqui", "click aqui", "pulsa", "presiona aqui", "toca aqui",
            "ingresa (?:aqui|al enlace|al link|en el enlace|en el link|a la pagina)", "ingrese (?:aqui|al enlace|al link|en el enlace|a la pagina)",
            "entra (?:aqui|al enlace|al link)", "sigue el enlace", "siga el enlace", "en el siguiente (?:enlace|link)", "clique", "acesse", "click here", "tap here"
        )
    )

    private val callPhone = Rule(
        "Te pide llamar o escribir a un número del propio mensaje", 0.22,
        Regex("\\b(?:llam|comunic|contact|escrib|marca|marque|whatsapp|ligue|entre em contato|call)\\w*[^.\\n]{0,40}?\\+?\\d[\\d \\-]{6,}\\d")
    )

    private val genericGreeting = Rule(
        "Usa un saludo genérico (\"Estimado cliente\") en vez de tu nombre", 0.12,
        rx("estimad[oa] (?:cliente|usuari[oa]|titular|socio)", "querid[oa] (?:cliente|usuari[oa])", "dear (?:customer|user|client)", "prezad[oa] cliente", "caro cliente")
    )

    private val remoteAccess = Rule(
        "Te pide instalar una app de control remoto o un archivo APK", 0.55,
        rx("anydesk", "teamviewer", "quicksupport", "rustdesk", "supremo", "\\.apk\\b", "instal[ae]r? (?:la|esta|nuestra) (?:app|aplicacion)", "descarg[ae]r? (?:la|esta|nuestra) (?:app|aplicacion)")
    )

    private val investment = Rule(
        "Promete inversiones o ganancias garantizadas", 0.35,
        rx("inversion (?:segura|garantizada)", "ganancias? (?:garantizad|diari|semanal|asegurad)", "criptomoneda", "bitcoin", "duplica (?:tu|su) dinero", "rendimientos? (?:garantizad|del \\d+)", "trabajo desde casa", "gana dinero", "renda extra")
    )

    private val textRules = listOf(
        urgency, accountThreat, credentialRequest, prizeStrong, prizeMild, refund, debt, delivery,
        familyScam, moneyRequest, codeForward, clickCta, callPhone, genericGreeting, remoteAccess, investment
    )

    // Señales tranquilizadoras (restan probabilidad)
    private val reassuring = listOf(
        Signal("Incluye un aviso típico de mensajes legítimos (\"no compartas este código\")", -0.45, SignalKind.POSITIVE) to
            rx("no (?:lo |la |los |las )?compartas", "no (?:lo |la )?comparta", "nunca (?:te |le )?(?:pediremos|solicitaremos|pedira|solicitara)", "nao compartilhe", "never share"),
    )

    // ---------------------------------------------------------------- enlaces

    private val urlRegex = Regex(
        "(?i)\\b(?:https?://[^\\s<>\"]+|www\\.[^\\s<>\"]+|(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+(?:com|net|org|info|biz|xyz|top|click|link|online|site|live|icu|shop|store|app|io|co|me|ly|gl|cc|tk|ml|ga|cf|gq|ru|cn|vip|club|work|support|help|bid|win|loan|mx|ar|cl|pe|ec|bo|py|uy|ve|br|es|pt|us|do|gt|hn|sv|ni|cr|pa|cu|pr)\\b(?:/[^\\s<>\"]*)?)"
    )

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "cutt.ly", "rebrand.ly", "shorturl.at", "rb.gy",
        "tiny.cc", "s.id", "t.ly", "bit.do", "acortar.link", "shre.ink", "v.gd", "buff.ly", "lnkd.in", "short.io", "linktr.ee", "encurtador.com.br", "wa.link"
    )

    private val suspiciousTlds = setOf(
        "xyz", "top", "click", "link", "online", "site", "live", "icu", "shop", "store", "vip", "club", "work", "support",
        "help", "bid", "win", "loan", "tk", "ml", "ga", "cf", "gq", "ru", "cn", "buzz", "monster", "rest", "cyou", "sbs", "cfd", "info"
    )

    private val secondLevel = setOf("com", "net", "org", "gob", "gov", "edu", "co", "mil", "nom")

    private val phishingHostWords = listOf(
        "login", "verif", "segur", "secure", "seguranca", "actualiz", "update", "valid", "desbloq", "unlock", "account", "cuenta",
        "soporte", "support", "cliente", "auth", "token", "banca", "bancaenlinea", "premio", "reembolso", "entrega", "rastreo", "tracking"
    )

    data class UrlInfo(val raw: String, val host: String, val https: Boolean)

    fun extractUrls(text: String): List<UrlInfo> = urlRegex.findAll(text).mapNotNull { m ->
        val raw = m.value.trimEnd('.', ',', ';', ':', ')', ']', '!', '?', '"', '\'')
        // Evita confundir abreviaturas o correos electrónicos ("juan@gmail.com") con enlaces
        val start = m.range.first
        if (start > 0 && text[start - 1] == '@') return@mapNotNull null
        val lower = raw.lowercase()
        val https = lower.startsWith("https://")
        val noScheme = lower.removePrefix("https://").removePrefix("http://")
        val hostPort = noScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = hostPort.substringAfter('@').substringBefore(':')
        if (!host.contains('.')) null else UrlInfo(raw, host, https)
    }.distinctBy { it.raw.lowercase() }.toList()

    /** Parte "registrable" del dominio: bbva en bbva.com.mx, seguridad-bbva en x.seguridad-bbva.xyz */
    fun registrableLabel(host: String): String {
        val labels = host.removePrefix("www.").split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return labels.firstOrNull() ?: ""
        val n = labels.size
        return if (n >= 3 && labels[n - 1].length == 2 && labels[n - 2] in secondLevel) labels[n - 3] else labels[n - 2]
    }

    private fun deLeet(s: String): String = s
        .replace("rn", "m").replace("vv", "w")
        .map {
            when (it) {
                '0' -> 'o'; '1' -> 'l'; '3' -> 'e'; '4' -> 'a'; '5' -> 's'; '7' -> 't'; '@' -> 'a'; '$' -> 's'
                else -> it
            }
        }.joinToString("")

    private fun analyzeUrl(u: UrlInfo, add: (Signal) -> Unit) {
        val host = u.host
        val tld = host.substringAfterLast('.')
        val label = registrableLabel(host)
        val bareHost = host.removePrefix("www.")

        if (bareHost in shorteners) add(Signal("Usa un acortador de enlaces que oculta el destino real ($bareHost)", 0.35))
        if (Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$").matches(host)) add(Signal("El enlace apunta a una dirección IP en lugar de un dominio", 0.50))
        if (host.contains("xn--")) add(Signal("El dominio usa caracteres camuflados (punycode) para imitar a otro", 0.45))
        if (tld in suspiciousTlds) add(Signal("El enlace usa una terminación de dominio poco fiable (.$tld)", 0.30))
        if (u.raw.lowercase().startsWith("http://")) add(Signal("El enlace no es seguro (http sin \"s\")", 0.15))
        if (bareHost.count { it == '.' } >= 4) add(Signal("El dominio tiene demasiados subdominios, típico de imitaciones", 0.20))
        if (u.raw.substringAfter("://", u.raw).substringBefore('/').contains('@')) add(Signal("El enlace esconde el destino real detrás de un \"@\"", 0.50))

        val compactHost = bareHost.replace("-", "").replace(".", "")
        val brandHit = brands.firstOrNull { b -> b.domainTokens.any { it.length >= 4 && compactHost.contains(it) } }
        if (brandHit != null && brandHit.domainTokens.none { it == label }) {
            add(Signal("El enlace menciona \"${brandHit.name}\" pero el dominio real es \"$label.$tld\": posible imitación", 0.55))
        } else if (brandHit == null) {
            val leet = deLeet(label)
            val leetBrand = brands.firstOrNull { b -> b.domainTokens.any { it.length >= 4 && leet.contains(it) } }
            if (leetBrand != null) add(Signal("El dominio \"$label\" imita a \"${leetBrand.name}\" cambiando letras por números o símbolos", 0.60))
        }
        val word = phishingHostWords.firstOrNull { compactHost.contains(it) }
        if (word != null && (brandHit == null || brandHit.domainTokens.none { it == label })) {
            add(Signal("El dominio contiene palabras de engaño (\"$word\")", 0.30))
        }
    }

    // ---------------------------------------------------------------- análisis principal

    fun analyze(input: String): AnalysisResult {
        val text = input.trim()
        if (text.isEmpty()) return AnalysisResult(0, RiskLevel.BAJO, emptyList(), emptyList(), emptyList(), emptyList())

        val norm = normalize(text)
        val signals = mutableListOf<Signal>()
        val categories = linkedSetOf<Category>()
        fun add(s: Signal) { if (signals.none { it.description == s.description }) signals += s }

        // Entidades mencionadas
        val mentioned = brands.filter { it.text.containsMatchIn(norm) }
        mentioned.forEach { categories += it.category }
        val specific = mentioned.filterNot { it.name.contains("genérico") }
        if (mentioned.isNotEmpty()) {
            val names = (specific.ifEmpty { mentioned }).take(3).joinToString(", ") { it.name.replace(" (genérico)", "") }
            add(Signal("Menciona una entidad conocida: $names", 0.08, SignalKind.INFO))
        }

        // Reglas de texto
        val matched = mutableSetOf<Rule>()
        for (rule in textRules) {
            if (rule.regex.containsMatchIn(norm)) {
                matched += rule
                rule.category?.let { categories += it }
                add(Signal(rule.description, rule.weight))
            }
        }
        if (credentialRequest !in matched && credentialMention.regex.containsMatchIn(norm)) {
            add(Signal(credentialMention.description, credentialMention.weight))
        }
        if (prizeStrong in matched) categories += Category.PREMIOS
        if (investment in matched) categories += Category.INVERSION

        // Enlaces
        val urls = extractUrls(text)
        if (urls.isNotEmpty()) {
            add(Signal(if (urls.size == 1) "Contiene un enlace" else "Contiene ${urls.size} enlaces", 0.15))
            urls.forEach { analyzeUrl(it) { s -> add(s) } }
        }

        // Combinaciones típicas de fraude
        val hasUrl = urls.isNotEmpty()
        val hasPhone = callPhone in matched
        if (mentioned.isNotEmpty() && hasUrl) add(Signal("Combina el nombre de una entidad con un enlace para que entres", 0.30))
        if (mentioned.isNotEmpty() && credentialRequest in matched) add(Signal("Dice ser una entidad y te pide datos que una entidad real nunca pide por mensaje", 0.35))
        if (urgency in matched && (hasUrl || hasPhone)) add(Signal("Mezcla urgencia con un enlace o número para que actúes sin pensar", 0.15))
        if (accountThreat in matched && (hasUrl || hasPhone)) add(Signal("Te asusta con un bloqueo y te da una \"solución\" inmediata", 0.20))
        if (familyScam in matched && moneyRequest in matched) add(Signal("Supuesto familiar con número nuevo que pide dinero: estafa muy común", 0.45))

        // Forma del mensaje
        if (Regex("!{2,}").containsMatchIn(text)) add(Signal("Usa muchos signos de exclamación", 0.06))
        val letters = text.filter { it.isLetter() }
        if (letters.length >= 20 && letters.count { it.isUpperCase() } > letters.length * 0.5) {
            add(Signal("Escribe gran parte del texto en MAYÚSCULAS", 0.08))
        }

        // Señales tranquilizadoras
        for ((signal, regex) in reassuring) if (regex.containsMatchIn(norm)) add(signal)

        // Combinación (noisy-OR)
        var notFraud = 1.0 - PRIOR
        signals.filter { it.weight > 0 }.forEach { notFraud *= (1.0 - it.weight) }
        var p = 1.0 - notFraud
        signals.filter { it.weight < 0 }.forEach { p *= (1.0 + it.weight) }
        val percent = (p * 100).toInt().coerceIn(1, 99)

        val level = when {
            percent < 25 -> RiskLevel.BAJO
            percent < 50 -> RiskLevel.MEDIO
            percent < 75 -> RiskLevel.ALTO
            else -> RiskLevel.MUY_ALTO
        }

        val ordered = signals.sortedWith(compareBy<Signal> { it.kind.ordinal }.thenByDescending { it.weight })
        return AnalysisResult(
            probability = percent,
            level = level,
            signals = ordered,
            categories = categories.map { it.label },
            urls = urls.map { it.raw },
            recommendations = recommendations(level, matched, hasUrl, hasPhone, categories),
        )
    }

    private fun recommendations(
        level: RiskLevel, matched: Set<Rule>, hasUrl: Boolean, hasPhone: Boolean, categories: Set<Category>,
    ): List<String> {
        val r = mutableListOf<String>()
        if (level == RiskLevel.BAJO) {
            r += "No se detectaron señales fuertes de fraude. Aun así, si tienes dudas, contacta a la entidad por sus canales oficiales."
        }
        if (hasUrl) r += "No abras los enlaces del mensaje. Entra escribiendo tú mismo la dirección oficial o usa la app oficial."
        if (credentialRequest in matched || codeForward in matched || level >= RiskLevel.ALTO) {
            r += "Ningún banco, operador ni proveedor te pedirá claves, PIN, CVV o códigos por SMS, WhatsApp, correo o llamada."
        }
        if (hasPhone) r += "No llames al número del mensaje: usa el que aparece en tu tarjeta, factura o en el sitio oficial."
        if (familyScam in matched || Category.FAMILIAR in categories) {
            r += "Verifica la identidad llamando al número antiguo de esa persona o haciendo una pregunta que solo ella sabría."
        }
        if (remoteAccess in matched) r += "Nunca instales apps de control remoto (AnyDesk, TeamViewer…) ni archivos APK a pedido de desconocidos."
        if (Category.PAQUETERIA in categories && level >= RiskLevel.MEDIO) {
            r += "Consulta el estado del envío solo en la web o app oficial de la empresa de paquetería, con tu número de guía."
        }
        if (prizeStrong in matched || investment in matched) r += "Desconfía de premios o ganancias que no solicitaste: nadie regala dinero por mensaje."
        if (level >= RiskLevel.ALTO) {
            r += "Si ya ingresaste datos o pagaste: llama de inmediato a tu banco para bloquear la tarjeta, cambia tus contraseñas y denuncia."
            r += "Reporta el mensaje como spam o fraude y luego elimínalo."
        }
        return r.distinct()
    }
}
