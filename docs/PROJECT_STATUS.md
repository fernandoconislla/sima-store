# Estado de SIMA Store — V1.3

Fecha de consolidación: 3 de diciembre de 2026.

## Implementado y comprobado

- Backend **Python 3.13 + FastAPI** (9 operaciones REST documentadas: 8 comerciales + 1 de licencias; no Node.js).
- Autenticación JWT, contraseñas con hash scrypt, SQLite persistente. Arranque Docker sin .env; **secreto JWT hardcodeado, fijo y público**, específico del laboratorio.
- Cinco títulos comerciales de 2026 como datos de demostración, incluyendo GTA VI, con portadas SVG originales no oficiales y claves ficticias. Catálogo, respuestas de error, Swagger y referencias visuales en inglés; precios ficticios en USD.
- Usuarios demo Alice (101) y Bob (102); **2 pedidos para cada uno** y claves de activación ficticias.
- Checkout ficticio, historial de compras y biblioteca independiente por usuario.
- Catálogo público con autenticación opcional: un JWT recibido se valida antes de servir el catálogo o el detalle; sin token el acceso sigue siendo público.
- Swagger `/api/docs` y OpenAPI `/api/openapi.json` derivados de los modelos FastAPI.
- Validador de licencias ficticias M1, autenticación independiente `X-API-Key`, endpoint `/license-validator/api/licenses/validate`, categoría propia **License Validator** en el Swagger único `/api/docs`; **mismo contenedor** y misma SQLite.
- Snapshot `docs/openapi.json` y prueba que verifica su sincronización.
- Guía de marca accesible en `/brand/`, isotipo de mando **V2 monocromático aprobado**, logotipos y mockup Android vectorial.
- Pruebas automatizadas Python/OpenAPI y Docker Compose real con comprobaciones HTTP (catálogo, Swagger, autenticación, historial, biblioteca y compras); se valida también la persistencia de JWT entre reinicios.

## No implementado todavía

- APK / pantallas Android Java + XML. Se dispone de identidad, tokens y mockup para implementar el cliente.
- Pasarela de pagos real (la compra es ficticia, deliberadamente).
- Integración Android de la credencial del validador y prueba de explotación M1 desde APK (pendiente); el servicio backend y su Swagger ya están disponibles.
- Escenarios OWASP Mobile Top 10 restantes (la clave JWT hardcodeada constituye una debilidad deliberada ya incluida).
- Incorporación del experimento M2 al producto SIMA Store.
- Verificación de la construcción Docker en Kali / instalación en Genymotion.

## Principios acordados

1. Una tienda de venta de **claves digitales**; no un lanzador de videojuegos.
2. Implementar y probar primero la aplicación funcional; añadir vulnerabilidades después.
3. Un contenedor Docker con Python/FastAPI y SQLite, `restart: "no"`.
4. Cambios de API: actualizar FastAPI/Pydantic, Swagger/OpenAPI, pruebas y README en el mismo cambio.
5. El repositorio principal y el laboratorio experimental M2 son **independientes**.

## Experimento M2 separado

- [Repositorio experimental `SIMA-store-exp`](https://github.com/fernandoconislla/SIMA-store-exp).
- Bibliotecas comparadas: jsoup **1.14.3** y **1.15.3**.
- Verificada en CI la diferencia de comportamiento del saneamiento para CVE-2022-36033.
- La prueba de explotación completa en Android/WebView sigue pendiente.

No presentar la mera presencia de una dependencia vulnerable como ejecución demostrada en Android.
