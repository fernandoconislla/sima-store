# SIMA Store — Guía de identidad visual (V2, paleta actual)

**Estado:** identidad vigente de SIMA Store y LLM Game Store. La implementación Android real se define en `android/app/src/main/res/values/colors.xml`, `values/themes.xml` y `values-night/themes.xml`. El mando V2 mantiene su geometría original.

## Paleta oficial: tres colores

| Color | HEX | Uso |
|---|---|---|
| Verde neón | `#39FF14` | Isotipo, botones primarios, indicadores activos y precios |
| Negro verdoso | `#151815` | Fondo, navegación y texto sobre verde |
| Blanco | `#FFFFFF` | Texto, iconos y elementos de contraste |

Se permiten tonos neutros y transparencias derivados para tarjetas y estados. Los colores semánticos de error (`#F25C66`), éxito (`#22C55E`) y deshabilitado (`#485048`) son independientes de los colores de marca. Las portadas de videojuegos conservan sus colores originales.

## Aplicación en Android

- Fondo principal oscuro `#151815`; texto blanco legible.
- CTA primario verde `#39FF14` con **texto oscuro `#151815`**.
- Botón secundario oscuro con borde y texto verde.
- Navegación activa, precios y puntos de atención en verde; textos secundarios atenuados.
- Acciones destructivas como Reset Lab en rojo semántico.
- Contrastar cada pareja de texto/fondo en las pantallas reales; no depender solo del color para comunicar estados.

Los nombres antiguos `sima_blue`, `sima_violet` y `sima_navy` continúan en Android únicamente como **alias de compatibilidad**. Sus valores vigentes se corresponden con verde, verde y negro verdoso respectivamente. No deben interpretarse como colores de marca adicionales.

## Logo y archivos canónicos

El mando V2 es un único trazado geométrico con cruceta y botones transparentes (`fill-rule="evenodd"`). No redibujar, deformar ni añadir degradados o símbolos de terceros.

| Ruta | Uso |
|---|---|
| `public/brand/controller-v2.svg` | Isotipo verde, fondo transparente |
| `public/brand/controller-white-v2.svg` | Isotipo blanco |
| `public/brand/icon.svg` | Isotipo verde sobre negro verdoso |
| `public/brand/logo-dark.svg` | Logotipo horizontal para fondo oscuro |
| `public/brand/logo-light.svg` | Logotipo horizontal para fondo claro |
| `public/brand/board.svg` | Tablero SVG de marca |
| `public/brand/home-android.svg` | Referencia vectorial de interfaz, no captura real |
| `public/brand/index.html` | Guía web de marca |
| `public/brand/tokens.json` | Colores y roles semánticos |
| `design/android/res/values/colors.xml` | Ejemplo de recursos de marca para Android |
| `design/android/res/drawable/ic_sima_controller.xml` | Recurso vectorial Android de referencia |

La interfaz visible utiliza inglés (en-US) y precios en dólares estadounidenses (USD). Los servicios de marca se sirven desde `http://localhost:8100/brand/` cuando está activo el backend, sin añadir operaciones comerciales a Swagger.

**Mantenimiento:** los tokens, SVG, guía de marca y pruebas de regresión deben actualizarse conjuntamente ante cambios en la identidad. No reemplazar los screenshots reales del README por mockups de marca.
