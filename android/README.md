# SIMA Store Android — estado y guía de implementación

> **Estado real del cliente recibido (4-dic-2026):** [CURRENT_STATE.md](CURRENT_STATE.md) documenta la inspección del ZIP de Android Studio, sus clases Java/XML, configuración `com.simastore`, `minSdk 26`, `targetSdk/compileSdk 37` y las brechas OWASP. **La documentación no implica que el código completo del ZIP se haya subido a GitHub.**


> **Guía actual de trabajo con Gemini:** [ANDROID_GEMINI_IMPLEMENTATION.md](../docs/ANDROID_GEMINI_IMPLEMENTATION.md) · [OWASP_MOBILE_LAB_SPEC.md](../docs/OWASP_MOBILE_LAB_SPEC.md). Las decisiones de seguridad posteriores prevalecen sobre las pantallas mínimas resumidas aquí.

**Idioma definido para la futura aplicación Android: inglés (en-US), precios en USD ($).** No mostrar `S/` ni textos comerciales en español.

**Todavía no existe un cliente Android funcional ni un APK definitivo.** La interfaz se implementará nativamente en **Java + XML**, sobre la API Python incluida en este repositorio.

## Identidad aprobada

Inspiración de jerarquía de interfaz: PlayStation App, sin reutilizar su logotipo ni sus activos.

| Color | Hex | Uso |
|---|---|---|
| Negro azulado | `#10131B` | Fondo, navegación |
| Azul eléctrico | `#2672E8` | Marca y CTA |
| Blanco | `#FFFFFF` | Texto e iconografía |
| Violeta | `#886AFF` | Promociones y acentos |

Isotipo oficial: **mando monocromático V2**. Usar el [trazado vectorial maestro](../public/brand/controller-v2.svg) y el [VectorDrawable Android](../design/android/res/drawable/ic_sima_controller.xml); evitar copiar el mando V1 de mockups anteriores. El diseño vectorial aprobado está en [`../public/brand/home-android.svg`](../public/brand/home-android.svg). Las variantes de logotipo y recursos están en [`../public/brand/`](../public/brand/); la guía detallada está en [`../docs/BRAND_GUIDE.md`](../docs/BRAND_GUIDE.md). Colores Android listos para copiar: [`../design/android/res/values/colors.xml`](../design/android/res/values/colors.xml).

## Pantallas mínimas

1. Inicio/catálogo con cinco juegos y búsqueda por título.
2. Detalle del videojuego.
3. Registro e inicio de sesión.
4. Carrito local y confirmación de compra ficticia.
5. Historial de pedidos.
6. Biblioteca de juegos adquiridos y claves digitales.
7. Perfil del usuario y salida local de sesión.

No incluir aún filtros por género, ordenamiento, paginación, suscripciones, reseñas ni otras funciones accesorias.

## Integración API

| Pantalla | Recurso API |
|---|---|
| Registro | `POST /api/auth/register` |
| Login | `POST /api/auth/login` |
| Inicio y búsqueda | `GET /api/games` o `GET /api/games?q=neon` |
| Detalle | `GET /api/games/{id}` |
| Compra | `POST /api/orders` (JWT) |
| Historial | `GET /api/orders` (JWT) |
| Biblioteca | `GET /api/library` (JWT) |
| Perfil | `GET /api/me` (JWT) |

**No usar `localhost` en el emulador** para conectar con Kali; configurar la IP de Kali accesible desde Genymotion y el puerto `8100`.

## Aceptación

Un usuario nuevo puede registrarse, autenticarse, explorar el catálogo, comprar y consultar una clave de activación en su biblioteca. Alice y Bob ven únicamente sus pedidos y licencias propios.
