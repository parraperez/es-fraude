# Cómo publicar «¿Es Fraude?» en Google Play

La app ya cumple los requisitos técnicos:
- Apunta a Android 16 (API 36).
- Tiene una versión para Google Play **sin botón de donación externa**.
- GitHub genera el archivo `.aab` firmado automáticamente.

Lo que sigue son los pasos que tienes que hacer tú.

---

## Paso 1 — Crear tu clave de firma (una sola vez)

La clave demuestra que las actualizaciones vienen de ti. **Guárdala con su contraseña en un lugar seguro**, por ejemplo en Google Drive y en una memoria USB. Nunca la subas al repositorio.

Necesitas `keytool`, que viene con Java y con Android Studio.

**Windows (PowerShell):**

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

**Mac / Linux:**

```bash
keytool -genkeypair -v -keystore upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Te pedirá una contraseña y algunos datos: nombre, ciudad y país. Si después te pide una segunda contraseña para la clave, **usa la misma**.

## Paso 2 — Darle la clave a GitHub (Secrets)

Primero convierte la clave a texto (base64).

**Windows (PowerShell):**

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks")) | Set-Content upload.b64
```

**Mac:**

```bash
base64 -i upload.jks | tr -d '\n' > upload.b64
```

**Linux:**

```bash
base64 -w0 upload.jks > upload.b64
```

Luego crea los secretos en GitHub:
1. Entra en https://github.com/parraperez/es-fraude/settings/secrets/actions.
2. Pulsa **New repository secret** y crea estos cuatro:

| Nombre | Valor |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | Todo el contenido del archivo `upload.b64` |
| `SIGNING_STORE_PASSWORD` | La contraseña que elegiste |
| `SIGNING_KEY_ALIAS` | `upload` |
| `SIGNING_KEY_PASSWORD` | La misma contraseña |

3. Borra el archivo `upload.b64`. El `upload.jks` guárdalo en lugar seguro.

## Paso 3 — Generar el archivo para Google Play

1. Ve a **Actions → Compilar APK → Run workflow** en GitHub. También se ejecuta solo con cada cambio.
2. Al terminar, descarga el artefacto **EsFraude-google-play-aab**. Dentro está `app-play-release.aab`: ese es el archivo que subes a Google Play.

Cada ejecución usa un número de versión mayor que la anterior, como exige Google Play.

## Paso 4 — Cuenta de desarrollador

1. Entra en https://play.google.com/console y crea una cuenta **Personal**.
2. Paga **25 USD**. Es un único pago.
3. Verifica tu identidad con tu documento y tu teléfono.

## Paso 5 — Publicar la política de privacidad

Google exige una política de privacidad en una dirección web pública. Ya está escrita en `docs/politica-de-privacidad.html`.

1. Abre el archivo y cambia `[ESCRIBE AQUÍ TU CORREO DE CONTACTO]` por tu correo.
2. Publícala de alguna de estas formas:
   - **Google Sites** (gratis): crea un sitio, pega el texto y pulsa **Publicar**.
   - **Repositorio público con GitHub Pages**: crea un repositorio público, por ejemplo `es-fraude-privacidad`, súbele el archivo con el nombre `index.html` y activa **Settings → Pages**.

## Paso 6 — Crear la app en Play Console

1. Pulsa **Crear app**:
   - Nombre: `¿Es Fraude? Detector de estafa`.
   - Idioma: Español (Latinoamérica).
   - Tipo: App.
   - Precio: Gratis.
2. Completa **Panel → Configura tu app** con las respuestas de `docs/ficha-google-play.md`:
   - Política de privacidad.
   - Acceso a la app.
   - Anuncios.
   - Clasificación de contenido.
   - Público objetivo.
   - Seguridad de los datos.
   - Funciones financieras.
3. Completa la **Ficha de Play Store** con los textos y los gráficos de `docs/graficos/`.
4. Agrega 2 a 4 capturas de pantalla tomadas en tu teléfono.

## Paso 7 — Prueba cerrada obligatoria (12 personas, 14 días)

Las cuentas personales nuevas deben probar la app con un grupo de personas antes de publicarla para todos.

1. Ve a **Pruebas → Prueba cerrada → Crear pista**.
2. Sube el `.aab` en **Crear nueva versión**.
3. Acepta **Firma de apps de Google Play**. Google guarda la clave final y tu `upload.jks` solo sirve para subir versiones.
4. En **Verificadores**, agrega los Gmail de **al menos 12 personas**: amigos, familia o compañeros.
5. Envíales el enlace de participación. Cada persona debe aceptar e instalar la app.
6. **Durante 14 días seguidos**, deben quedar al menos 12 personas inscritas. Pídeles que abran la app algunas veces y, si quieren, que dejen comentarios.

## Paso 8 — Pasar a producción

1. Después de los 14 días aparece **Solicitar acceso a producción** en el Panel.
2. Responde el cuestionario sobre la prueba: quiénes probaron la app, qué comentarios hubo y qué mejoraste.
3. Cuando Google lo apruebe, ve a **Producción → Crear nueva versión**, sube el `.aab` más reciente y envíalo a revisión.
4. La revisión suele tardar unos días.

---

## Consejos para que no la rechacen

- No uses logos de bancos ni de operadores en la ficha ni en las capturas.
- No digas que la app es «oficial» ni que es «100 % efectiva». Ya dice que es una estimación.
- Las donaciones solo van en la versión web. En la ficha de Play no pidas donaciones por PayPal u otros medios externos.

## Versión web con donación

El artefacto **EsFraude-web-apk-firmado** es un APK con el botón de donación, para compartir desde tu web o redes. Para activar el botón, pon tu enlace en `app/src/main/res/values/config.xml`.
