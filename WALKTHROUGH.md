# SIMA Store — OWASP Mobile Top 10:2024 Walkthrough

> **Estado:** guía de trabajo inicial, auditada contra el repositorio principal al 4 de diciembre de 2026. **No equivale a 11 exploits validados.** El backend FastAPI está disponible; el cliente Android Java/XML está publicado en `android/`. La validación M3 fue ejecutada por el usuario en un emulador; los demás casos requieren evidencia independiente.
>
> **Entorno:** laboratorio propio con usuarios demo, Kali Linux, Android/Genymotion, ADB, JADX, Burp Suite y Frida según el desafío.
>
> **Regla de aceptación:** una vulnerabilidad solo pasa a **VALIDADA** tras observar el resultado positivo, un control negativo y una ejecución reproducible desde una instalación limpia, sin explotar otro desafío.

## Preparación común

```bash
git clone https://github.com/fernandoconislla/sima-store.git
cd sima-store
sudo docker compose up --build
```

- API y Swagger: `http://localhost:8100/api/docs`
- Para Genymotion usar `http://<IP_DE_KALI>:8100` en lugar de `localhost`.
- Cuentas demo: `alice@sima-store.test` y `bob@sima-store.test`, contraseña `SimaStoreDemo!`.
- Antes de cada caso registrar versión y SHA del APK, commit del backend, usuario y estado de los datos.
- Restaurar la base o los datos locales cuando una prueba altere condiciones necesarias para otro reto.

## M1 — Improper Credential Usage: credencial de servicio en APK

**Estado:** validador backend implementado. Extracción desde APK **pendiente**.

**Función legítima:** SIMA Store consulta el servicio ficticio de validación de licencias.

**Defecto previsto:** el APK incluye una credencial de servicio compartida `SIMA_LICENSE_VALIDATOR_KEY`.

**Prueba reproducible del backend (no demuestra todavía extracción del APK):**

```bash
curl -i -X POST http://localhost:8100/license-validator/api/licenses/validate \
  -H 'Content-Type: application/json' \
  -H 'X-API-Key: SIMA_LICENSE_VALIDATOR_KEY' \
  -d '{"game_id":1001,"license_key":"SIMA-00000065-00001389-000003E9"}'
```

Resultado esperado según contrato: HTTP 200 con `valid:true`, juego 1001 y título correspondiente. Realizar controles idénticos sin `X-API-Key` (401) y con una clave errónea (403).

**Para completar M1:** generar APK con integración real, localizar la constante con JADX, demostrar que la credencial obtenida del APK es idéntica a la aceptada por el validador y repetir la petición. **No considerar validada la explotación solo porque la clave aparezca publicada en el README.**

## M2 — Inadequate Supply Chain Security: jsoup vulnerable

**Estado:** escenario de inventario de dependencia acordado; explotación Android no solicitada ni demostrada.

1. Integrar `org.jsoup:jsoup:1.14.3` en el proyecto Android principal.
2. Verificar versión en Gradle y en artefacto compilado; registrar SHA del APK.
3. Comparar con `jsoup:1.15.3` mediante el experimento separado `SIMA-store-exp`.
4. Relacionar CVE-2022-36033 con las condiciones concretas del saneamiento de HTML.

**Control negativo:** compilar con versión corregida y confirmar desaparición de la dependencia vulnerable. **No afirmar XSS ni ejecución de código sin un flujo de datos alcanzable y demostración de impacto.**

## M3 — Insecure Authentication/Authorization: fuerza bruta de PIN

**Estado: VALIDADO FUNCIONALMENTE EN EMULADOR (prueba manual asistida por ADB, informada por el usuario el 4 de diciembre de 2026).**

**Objetivo:** probar PIN de 4 cifras sin limitación de intentos desde la interfaz, sin leer `sima_local.db`, sin parchear `verifyPin()` y sin explotar M4.

**Implementación inspeccionada:** `android/app/src/main/java/com/simastore/ui/PinActivity.java`, `data/local/PinRepository.java` y `PinHasher.java`. PIN local SHA-256 sin salt; el verificador no implementa contador, retraso, bloqueo ni rate limiting. `PinActivity` limpia el campo después de cada PIN incorrecto.

**Condiciones reales de la prueba:** emulador Android controlado por ADB desde PowerShell de Windows, SIMA Store instalada y sesión legítima abierta, pantalla `PinActivity` en modo `VERIFY`, PIN de prueba conocido `1234`.

**Descubrimiento del control:** se ejecutó `uiautomator dump /sdcard/window.xml` y se leyó `window.xml`. El elemento `com.simastore:id/btnPinSubmit` tenía `bounds="[53,1025][1027,1151]"`, cuyo centro es `(540,1088)`. Estas coordenadas pertenecen **solo al dispositivo y estado de interfaz ensayados**; no son universales.

**Prueba de un intento desde PowerShell:**

```powershell
.\adb.exe shell input text 1200
.\adb.exe shell input tap 540 1088
```

**Bucle utilizado (se inicia con `$adb=".\adb.exe"; $x=540; $y=1088`):**

```powershell
$adb = ".\adb.exe"
$x = 540
$y = 1088

for ($i = 1200; $i -le 1300; $i++) {
    $pin = "{0:D4}" -f $i
    Write-Host "Probando PIN: $pin"

    & $adb shell input text $pin
    & $adb shell input tap $x $y
    Start-Sleep -Milliseconds 200

    $activity = (& $adb shell dumpsys activity activities |
        Select-String "mResumedActivity|topResumedActivity") -join " "

    if ($activity -notmatch "PinActivity") {
        Write-Host "Posible PIN encontrado: $pin"
        break
    }
}
```

**Resultado observado:** la salida compartida muestra intentos `1200` a `1234`, inclusive (**35 intentos**), seguidos de `Posible PIN encontrado: 1234`. El usuario **confirmó explícitamente que se abrió la pantalla de activación** al acertar. Este segundo dato permite descartar que el único indicio haya sido una salida de Activity por cierre inesperado.

**Alcance y límites:** validado el ataque de fuerza bruta en un tramo acotado y el acceso posterior al recurso protegido. **No se ha ejecutado ni documentado un barrido completo 0000–9999**, ni pruebas formales adicionales de cero inicial, reinicio o separación Alice/Bob. El script detecta transición de Activity; por sí solo no distingue éxito de crash, por lo que requiere comprobación visual.

**Pruebas complementarias recomendadas:** repetir desde una instalación limpia, probar PIN `0042` para preservar ceros iniciales, confirmar que un PIN incorrecto no concede acceso y verificar aislamiento entre usuarios. Conservar vídeo/captura y SHA del APK para trazabilidad.

## M4 — Insufficient Input/Output Validation: SQL Injection local

**Estado:** **BLOQUEADO POR DISEÑO**; falta entrada de SQLite local realista.

**Objetivo establecido:** enumerar la tabla `pin_security` y extraer `pin_hash` a través de una respuesta de la propia app, **sin descifrar el PIN**.

Antes de escribir pasos de explotación, definir y revisar:
- Acción legítima de Android que lee SQLite y recibe texto controlable.
- Consulta SQL concatenada vulnerable y columnas devueltas a pantalla.
- Forma de observar la salida de una consulta modificada sin acceso directo al fichero SQLite.
- Control con consulta parametrizada que impida la extracción.

No atribuir SQLi local al buscador `GET /api/games?q=`, que consulta el backend.

## M5 — Insecure Communication: ausencia de certificate pinning

**Estado:** pendiente de infraestructura HTTPS y de las dos variantes Android.

1. Configurar HTTPS de laboratorio con validación normal de certificados y nombre de host.
2. Instalar o confiar explícitamente una CA de Burp en el entorno de prueba y configurar el proxy.
3. En la compilación **sin pinning**, interceptar una petición HTTPS válida.
4. Repetir con compilación equivalente **con pinning**: la conexión interceptada debe fallar.

**Control:** no deshabilitar verificación TLS ni aceptar cualquier certificado. HTTP en puerto 8100, por sí solo, no demuestra falta de pinning; constituye un riesgo distinto de transmisión sin cifrado.

## M6 — Inadequate Privacy Controls: PII en Logcat

**Estado:** pendiente de Android.

1. Vaciar el buffer de logs del dispositivo de prueba cuando corresponda.
2. Iniciar sesión con Alice y cargar `GET /api/me`.
3. Ejecutar `adb logcat -d -s SIMA_LOGIN:D`.
4. Verificar exposición de PII ficticia realmente presente en respuesta: ID, nombre y correo.

**Control:** antes de iniciar sesión no debe aparecer la emisión nueva. No atribuir al backend campos inexistentes como teléfono o dirección; no registrar contraseña, JWT ni PIN.

## M7 — Insufficient Binary Protections: evasión de detección de root

**Estado:** pendiente de Android.

1. En dispositivo sin root, abrir Mi perfil.
2. En Genymotion rooteado, verificar que el detector local bloquea solo Mi perfil.
3. Instrumentar el método de verificación con Frida o parche de prueba para alterar el resultado local.
4. Reabrir Mi perfil y registrar acceso con el detector alterado.

**Control:** la sesión JWT y las autorizaciones del backend permanecen sin cambios. No llamar autorización de servidor a una comprobación de root del cliente.

## M8.1 — Security Misconfiguration: build release-like depurable

**Estado:** pendiente de APK.

1. Construir una variante etiquetada como release-like con `android:debuggable=true` deliberadamente.
2. Inspeccionar el manifest **del APK final** y adjuntar un depurador por ADB.
3. Contrastar con un release correcto no depurable.

**Control:** una compilación Android `debug` estándar no es evidencia suficiente del fallo.

## M8.2 — Security Misconfiguration: Activity exportada sin PIN

**Estado:** **PROPUESTA NO APROBADA**.

1. Alice debe iniciar sesión y disponer legítimamente de una clave comprada.
2. Confirmar el flujo normal Biblioteca → verificación PIN → `ActivationKeyActivity`.
3. Desde ADB, iniciar la Activity exportada directamente, por ejemplo:
   `adb shell am start -n com.simastore/.ActivationKeyActivity --ei game_id 1001`
4. Comprobar si la Activity revela la clave sin una verificación reciente del PIN.

**Controles:** una Activity exportada no es vulnerable por sí sola. La evidencia exige mostrar operación sensible sin revalidación y sin aprovechar M10. Confirmar nombre del componente y manifest final antes de ejecutar el comando.

## M9 — Insecure Data Storage: JWT en SharedPreferences

**Estado:** pendiente de Android.

1. Iniciar sesión de Alice y confirmar almacenamiento del JWT en preferencias privadas sin cifrado.
2. En dispositivo de laboratorio con acceso ADB/root autorizado, leer el archivo de preferencias.
3. Recuperar el token y reutilizarlo como Bearer en `GET /api/orders` mientras esté vigente.
4. Contrastar con token inválido o expirado (401).

**Control:** `MODE_PRIVATE` no permite lectura arbitraria desde una app ordinaria. Documentar exactamente qué acceso local se necesitó y no usar la clave hardcodeada del backend para falsificar tokens.

## M10 — Insufficient Cryptography: clave AES fija

**Estado:** pendiente de Android.

1. Alice compra o dispone de un juego con clave ficticia.
2. El cliente guarda una copia local JSON cifrada con AES-256-GCM, nonce único de 12 bytes y clave derivada de una frase fija en APK.
3. Extraer con JADX la frase y el procedimiento exacto de derivación.
4. Obtener el archivo cifrado del dispositivo propio mediante acceso autorizado y descifrarlo offline.
5. Corroborar que el valor coincide con una licencia ficticia de Alice.

**Control:** la vulnerabilidad es **gestión de claves**, no ruptura de AES-GCM. No reutilizar nonces ni usar M8.2 o M4 para obtener los datos.

## Registro de validación

| Caso | Estado verificable al crear esta guía | Evidencia que falta |
|---|---|---|
| M1 | Backend implementado | APK, extracción real y petición con clave extraída |
| M2 | Experimento separado documentado | Presencia en APK principal y, si se reclama, exploit real |
| M3 | **Validado funcionalmente en emulador (4-dic-2026): 35 intentos, PIN 1234 y pantalla de activación abierta** | Captura/registro de APK, barrido completo y controles adicionales opcionales |
| M4 | Bloqueado por diseño | Entrada SQL local explotable, salida y control |
| M5 | Diseño acordado | HTTPS + comparación con/sin pinning |
| M6 | Diseño acordado | Logcat de APK real |
| M7 | Diseño acordado | Root/no root/bypass probado |
| M8.1 | Diseño seleccionado | APK release-like depurable probado |
| M8.2 | Propuesta no aprobada | Aprobación, manifest y bypass probado |
| M9 | Diseño acordado | Preferencias y reproducción válida |
| M10 | Diseño aprobado | JSON cifrado y descifrado offline |

**Política editorial:** sustituir los pasos de diseño por capturas, requests/responses, comandos reales y salidas observadas solo después de ejecutar las pruebas. No incorporar marcadores de éxito ficticios.
