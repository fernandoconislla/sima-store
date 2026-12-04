# SIMA Store — Guía de identidad visual (v1.1, isotipo V2)

**Estado:** aprobada para el futuro cliente Android (Java + XML). Referencia de experiencia: PlayStation App; la marca, el nombre y el isotipo son originales y no se copian marcas de terceros.

## Paleta de marca: 4 colores

| Token | HEX | Uso obligatorio |
|---|---|---|
| `navy` | `#10131B` | Fondo principal, encabezado, navegación, superficies oscuras |
| `blue` | `#2672E8` | Identidad, botones primarios, enlaces, estados activos |
| `white` | `#FFFFFF` | Textos principales, iconos y contraste |
| `violet` | `#886AFF` | Promociones, etiquetas y acentos limitados |

No incluir **verde lima `#C6F464`** ni azul noche anterior `#101529`; pertenecen a propuestas descartadas.

**Nota:** cuatro colores de marca no implican solo cuatro valores de interfaz. Pueden emplearse transparencias y tonos derivados para superficies, overlays, sombras y estados, sin agregar otro color de identidad. Los colores semánticos (p. ej. error) se definen de forma independiente cuando se implementen estados de validación.

## Jerarquía para Android

1. Pantalla mayormente oscura: `navy`, no blanco.
2. CTA como **Comprar**, **Ver juego**, **Continuar**: `blue` con texto blanco. Enviar al carrito local y confirmar pedido según el flujo funcional de la API.
3. Textos primarios e iconos: `white` sobre `navy`.
4. Promociones/eventos/badges: `violet`, preferiblemente con texto negro azulado para etiquetas pequeñas. Evitar texto blanco pequeño sobre violeta.
5. Tarjetas: `navy` con overlay blanco de baja opacidad; se puede usar un contorno blanco al 10–15 %.
6. Barra inferior: fondo `navy`, elemento activo `blue`, inactivos `white` atenuado.
7. Las portadas de videojuegos pueden contener sus ilustraciones propias: no son parte de la paleta de la marca, pero no deben obligar a cambiar los colores del sistema.

## Logo

- **Isotipo:** mando geométrico **V2 monocromático**; no bolsa de compras.
- **Logotipo principal:** `public/brand/logo-dark.svg` para fondos oscuros.
- **Versión secundaria:** `public/brand/logo-light.svg` para fondos claros.
- **Isotipo:** `public/brand/icon.svg` para diseño de icono Android, adaptable como VectorDrawable.
- Conservar proporciones originales, espacio de respeto de al menos 12 % del tamaño del isotipo y no aplicar degradados a los archivos oficiales.
- No copiar mando / símbolos oficiales de PlayStation.

## Tipografía y componentes

Fuente de interfaz: **Roboto / sistema Android**. Títulos de sección en 20–24sp, títulos de tarjetas 14–16sp, cuerpo 14sp, etiquetas 12sp. Usar mínimos táctiles de 48dp. Evitar texto sobre portadas sin un overlay que garantice contraste.

Valores Android disponibles en `design/android/res/values/colors.xml`, listos para copiar a `app/src/main/res/values/colors.xml` del proyecto Android:

```xml
<resources>
    <color name="sima_navy">#10131B</color>
    <color name="sima_blue">#2672E8</color>
    <color name="sima_white">#FFFFFF</color>
    <color name="sima_violet">#886AFF</color>
</resources>
```

Ejemplo de botón primario: fondo `@color/sima_blue`, texto `@color/sima_white`, altura mínima `48dp`, esquinas `12dp`. La validación de contraste WCAG debe efectuarse por combinación de primer plano y fondo en las pantallas finales.

## Contraste (WCAG 2.x)

- Blanco sobre `navy`: **18.57:1** — adecuado para texto.
- Blanco sobre `blue`: **4.51:1** — cumple AA para texto normal en estos valores.
- Blanco sobre `violet`: **3.78:1** — **no** cumple AA para texto normal. Usar texto `navy` sobre `violet` o reservar violeta para elementos decorativos.
- Azul sobre `navy`: **4.12:1** — no alcanza AA para texto normal; usarlo en iconos grandes/acento o con blanco como texto.

## Recursos disponibles dentro del repositorio

| Archivo | Propósito |
|---|---|
| `public/brand/index.html` | Guía visual navegable |
| `public/brand/board.svg` | Lámina integral de identidad en SVG |
| `public/brand/home-android.svg` | Mockup vectorial de inicio vertical |
| `public/brand/icon.svg` | Isotipo de mando |
| `public/brand/logo-dark.svg` | Logotipo sobre fondo oscuro |
| `public/brand/logo-light.svg` | Logotipo sobre fondo claro |
| `public/brand/tokens.json` | Colores y roles consumibles por frontend/Android |
| `design/android/res/values/colors.xml` | Paleta Android lista para importar |

Cuando el backend está levantado con Docker:

- Guía navegable: **http://localhost:8100/brand/**
- Lámina SVG: **http://localhost:8100/brand/board.svg**
- Mockup Android: **http://localhost:8100/brand/home-android.svg**

Estos recursos se sirven como archivos estáticos. **No agregan endpoints comerciales a la API ni modifican Swagger**. Si se modifica la API, la documentación de Swagger y su snapshot OpenAPI se siguen actualizando en el mismo cambio. Si se modifica la identidad, actualizar recursos, tokens, la guía y sus pruebas de consistencia.

## Isotipo oficial V2 — mando monocromático

**Estado:** aprobado. Esta versión sustituye al mando multicolor V1. Mantener exactamente la silueta y los calados de controles del recurso maestro.

### Construcción

- Silueta continua y simétrica de mando, **sin bolsa ni carrito**.
- Cruceta y cuatro botones recortados dentro del mismo trazado mediante `fill-rule="evenodd"`.
- **Una sola tinta para el símbolo:** azul eléctrico `#2672E8`. La cruz y los botones son espacios transparentes, no piezas dibujadas en un segundo color.
- Sin violeta, degradados, contornos, joysticks, sombras ni símbolos exclusivos de fabricantes de consolas.
- Sistema vectorial de origen `256 × 256` con `viewBox="0 0 256 256"`; conservar proporciones y centrado.

### Recursos canónicos

| Ruta | Uso |
|---|---|
| `public/brand/controller-v2.svg` | Fuente maestra, mando azul con fondo transparente |
| `public/brand/controller-white-v2.svg` | Variante monocromática invertida para fondos oscuros |
| `public/brand/icon.svg` | Icono Android: azul V2 sobre fondo negro azulado `#10131B` |
| `public/brand/logo-dark.svg` | Marca horizontal para fondo oscuro, geometría V2 |
| `public/brand/logo-light.svg` | Marca horizontal para fondo claro, geometría V2 |
| `public/brand/board.svg` | Lámina de identidad visual V2 |
| `design/android/res/drawable/ic_sima_controller.xml` | VectorDrawable para Android Java/XML (`android:fillType="evenOdd"`) |

### Reglas de uso en Android

1. Para el icono de la aplicación utilizar la composición V2 de `icon.svg`; crear los recursos de adaptive icon compatibles con Android cuando se implemente el APK. Un SVG no se emplea directamente como `mipmap`.
2. Preferir isotipo a **48dp o más**; probar su lectura y la visibilidad de los huecos a 24–32dp.
3. Conservar una zona de respeto de al menos **12 % del ancho del contenedor** alrededor de la silueta cuando aparezca aislada.
4. En fondos claros se usa el símbolo azul. En fondos oscuros puede utilizarse el azul o la variante blanca, según legibilidad; no introducir rellenos de color en los agujeros.
5. No deformar, rotar ni añadir sombras al logotipo. El violeta `#886AFF` pertenece a la **interfaz**, no al mando.

### Validación y control de cambios

- Comparar el resultado vectorial con el maestro, no redibujar el mando en cada Activity.
- Verificar que los colores presentes en el símbolo maestro sean exactamente `#2672E8` y en la versión inversa `#FFFFFF`.
- Verificar que las versiones icono, logotipos y mockups usen la geometría aprobada y que la guía y pruebas se actualicen junto con cualquier cambio.
- Los mockups antiguos con mando V1 se consideran históricos y no deben utilizarse como fuente de implementación.
- La modificación visual no altera los ocho endpoints del backend ni la documentación Swagger.


## Idioma y moneda de la tienda

La interfaz comercial final de SIMA Store, sus pantallas Android y los mockups visibles utilizan **inglés (en-US)** y precios en **USD ($)**. Las guías internas para el equipo pueden mantenerse en español. Los ocho endpoints y sus nombres JSON no cambian.
