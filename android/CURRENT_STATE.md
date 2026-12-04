# SIMA Store — Estado del cliente Android recibido

**Fecha de revisión:** 4 de diciembre de 2026  
**Fuente examinada:** `SIMAStore.zip`, archivo compartido por el autor.  
**Tipo de evidencia:** inspección estática del proyecto recibido, **no** compilación limpia o prueba instrumentada.  
**Importante:** este documento reporta el estado de la versión Android **recibida**. No certifica que todo su código fuente esté versionado en GitHub. La publicación integral de los archivos debe realizarse separadamente.

## Identidad técnica del proyecto recibido

- Proyecto Android Studio: `SIMA Store`.
- Package / namespace / applicationId: `com.simastore` (sustituye al `com.sima.store` de documentos históricos).
- Java 17 + XML / Android Views.
- Gradle Kotlin DSL en archivos de construcción; **código de aplicación en Java**, no Kotlin.
- `minSdk = 26`; `targetSdk = 37`; `compileSdk = 37` tal y como aparecen en el ZIP; esto prevalece sobre valores propuestos antiguos, sujeto a revisión de toolchain.
- El ZIP original contiene el resultado de compilaciones debug, pero **no hay verificación de compilación limpia** en esta auditoría.
- No subir caché `.gradle/`, `.idea/`, `build/`, `local.properties` ni APK generado al repositorio fuente.

## Funciones presentes en archivos Java/XML

| Área | Archivos observados | Estado confirmado |
|---|---|---|
| Inicio y navegación | `MainActivity`, `StoreFragment`, layouts, menú inferior | Código presente |
| Catálogo y detalle | `GameAdapter`, `GameDetailActivity` | Código presente |
| Carrito | `CartActivity`, `CartStore`, `CartAdapter` | Código presente |
| Registro/autenticación | `RegisterActivity`, `LoginActivity`, `SessionStore` | Código presente |
| Historial | `OrdersFragment`, `OrderAdapter` | Código presente |
| Biblioteca | `LibraryFragment`, `LibraryAdapter` | Código presente |
| PIN | `PinActivity`, `PinHasher`, `PinDatabaseHelper`, `PinRepository` | Código presente |
| Claves de activación | `ActivationKeyActivity` | Código presente |
| Cuenta/perfil | `AccountFragment`, `ProfileActivity` | Código presente |
| API | `ApiClient`, `JsonParsers`, `ApiException` | Código presente |
| Dirección del backend | `ServerConfigStore`, `ServerConfigDialog` | Código presente |

**API:** `ApiClient` llama al contrato FastAPI vigente: `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/me`, `GET /api/games`, `GET /api/games/{id}`, `POST /api/orders`, `GET /api/orders`, `GET /api/library`. No asumir funcionalidad real si backend no está accesible.

## Hallazgos relacionados con las vulnerabilidades

| ID | Inspección estática actual | Próximo paso |
|---|---|---|
| M1 | Integración de clave de servicio hardcodeada no identificada | Añadir servicio ficticio mínimo y credencial de prueba |
| M2 | Dependencia jsoup 1.14.3 no incluida en `app/build.gradle.kts` | Incorporar biblioteca solamente, según el diseño aprobado |
| M3 | PIN local de 4 dígitos, hash SHA-256 y verificación local presentes | Validar fuerza bruta real por ADB/UI sin manipular verificador |
| M4 | Hash PIN guardado en `pin_security(pin_hash)`; no aparece entrada SQLite inyectable acordada | Definir y validar mecanismo de SQLi local antes de implementarlo |
| M5 | Configuración de red de desarrollo permite HTTP | Implementar prueba específica HTTPS sin certificate pinning; no confundir HTTP con pinning |
| M6 | Registro deliberado de PII en Logcat no confirmado | Incorporar y verificar solo datos ficticios en flujo de login/perfil |
| M7 | Root detection de perfil no identificada | Implementar control solo en Mi perfil, sin afectar demás pantallas |
| M8.1 | Existe APK debug generado | Distinguir debug normal de build release-like mal configurado |
| M8.2 | `ActivationKeyActivity` tiene `android:exported="false"` | Definir variante vulnerable y ataque de Intent independiente del PIN |
| M9 | Sesión JWT almacenada con `SharedPreferences` | Validar extracción y reutilización en un entorno de laboratorio autorizado |
| M10 | Cifrado AES-GCM de JSON con clave fija aún no implementado | Añadir archivo cifrado local y prueba offline |

**Detalle de M8.2:** el código observado de `ActivationKeyActivity` exige extras `extra_pin_verified=true` y `extra_license_key` con texto no vacío. Actualmente la Activity no es exportada. Cambiar solamente el flag `exported` **no produce automáticamente** la prueba previamente descrita con `game_id`; el flujo vulnerable debe diseñarse y validarse explícitamente.

## Documentos del proyecto y precedencia

- Fuente funcional del Android en la versión ZIP recibida.
- `docs/ANDROID_GEMINI_IMPLEMENTATION.md`: guía inicial; algunos valores ya difieren del proyecto implementado.
- `docs/OWASP_MOBILE_LAB_SPEC.md`: objetivos de retos, **no** afirmación de implementación.
- `docs/openapi.json`: contrato del backend existente.
- `docs/BRAND_GUIDE.md`: identidad visual aprobada.

**En caso de contradicción, no sobrescribir código implementado por instrucciones viejas sin antes comparar el comportamiento y justificar la migración.**

## Preparación para publicación de código fuente

El archivo Android Studio recibido contiene 120 ficheros candidatos a fuente/configuración, de los que debe excluirse `local.properties`. La copia reproducible preparada contiene **119 archivos** con prefijo `android/`, omitiendo artefactos generados y configuraciones locales. Para publicar el proyecto completo en GitHub, añadir estos archivos en `android/`, conservando el archivo `android/README.md` original (que es documentación), y hacer un commit. No sustituir archivos del backend ni `docs/openapi.json` por el ZIP Android.

**Instrucciones para usuario con Android Studio, después de incorporar la carpeta `android/` limpia a una copia local del repositorio:**
```bash
git add android/
git commit -m "feat(android): import current SIMA Store Java XML client"
git push origin main
```

**Nota:** los comandos presuponen una copia local del repositorio con remote y permisos configurados. No ejecutarlos sobre una copia sin revisión de cambios.
