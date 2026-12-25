# ¿Es Fraude? — Detector de phishing para Android

App gratuita que analiza mensajes sospechosos (SMS, WhatsApp, correo) y estima la
**probabilidad de que sean fraude o phishing**, sobre todo los que dicen venir de
**bancos, operadores telefónicos y proveedores de internet**.

## Qué hace

- **Probabilidad de 0 a 100 %** y nivel de riesgo (bajo / medio / alto / muy alto).
- **Explica por qué**: lista cada señal detectada (urgencia, amenaza de bloqueo,
  petición de claves, enlace falso, acortador, dominio que imita a un banco, etc.).
- **Detecta a quién intenta suplantar**: banco o billetera, operador telefónico,
  proveedor de internet, servicios digitales, paquetería, gobierno o un familiar.
- **Analiza los enlaces**: acortadores (bit.ly…), IPs, dominios raros (.xyz, .top…),
  imitaciones como `bbva-seguridad.xyz` o `paypa1.com`, punycode, http sin "s".
- **Recomendaciones** concretas de qué hacer.
- Funciona en **español y portugués** (y algo de inglés).
- **Privacidad total**: no tiene permiso de internet. Nada sale del teléfono.
- **Donación voluntaria**: un botón opcional. La app funciona igual sin donar.

## Cómo se usa

1. Abre la app y pega el mensaje (botón **Pegar**), o
2. desde WhatsApp/SMS, mantén pulsado el mensaje → **Compartir** → **¿Es Fraude?**, o
3. selecciona texto en cualquier app → menú **¿Es fraude?**

## Configurar el enlace de donación

Edita `app/src/main/res/values/config.xml` y pon tu enlace (Ko-fi, PayPal, Mercado Pago, Buy Me a Coffee…):

```xml
<string name="donation_url" translatable="false">https://ko-fi.com/tu_usuario</string>
```

Si lo dejas vacío, el botón de donación no aparece.

Hay dos versiones de la app:

| Versión | Botón de donación | Para |
|---|---|---|
| `play` | Oculto siempre (política de pagos de Google Play) | Google Play |
| `web` | Visible si hay enlace | Tu web, APK directo |

## Publicar en Google Play

Sigue la guía [`docs/PUBLICAR-EN-GOOGLE-PLAY.md`](docs/PUBLICAR-EN-GOOGLE-PLAY.md).
Los textos de la ficha y los gráficos están en [`docs/`](docs/).

## Compilar

**Opción A — Android Studio:** abre la carpeta `EsFraude` y pulsa ▶ Run.

**Opción B — Terminal** (con Android SDK instalado):

```bash
./gradlew assemblePlayDebug assembleWebDebug
# APKs en app/build/outputs/apk/<versión>/debug/
```

**Opción C — Sin instalar nada:** sube el proyecto a GitHub. El workflow
`.github/workflows/build.yml` compila automáticamente y deja el APK en
*Actions → (última ejecución) → Artifacts → EsFraude-apk-prueba*.

Pruebas del motor de análisis: `./gradlew testPlayDebugUnitTest`

## Estructura

```
app/src/main/java/com/esfraude/app/
├── MainActivity.kt            # Interfaz
└── analyzer/
    ├── FraudAnalyzer.kt       # Motor de reglas y puntuación
    └── Models.kt              # Resultado, niveles, categorías
```

### Cómo se calcula la probabilidad

Cada señal tiene un peso (0–1). Se combinan con un "O ruidoso":
`P = 1 − (1 − 0,04) · Π(1 − peso)`. Las señales tranquilizadoras
(p. ej. "no compartas este código") reducen el resultado. Para añadir
bancos u operadores de tu país, agrega una línea en la lista `brands`
de `FraudAnalyzer.kt`.

**Es una estimación, no una certeza.** Ante la duda, contacta a la entidad por sus canales oficiales.
