# SIMA Store — Guía de identidad visual (v1.0)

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

- **Isotipo:** mando de videojuegos geométrico propio; no bolsa de compras.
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
