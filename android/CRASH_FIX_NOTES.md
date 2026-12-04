# SIMA Store — corrección de cierres (4-dic-2026)

Se corrigió la reutilización de instancias Fragment eliminadas mediante FragmentTransaction.replace(), que había desregistrado ActivityResultLauncher. MainActivity crea un Fragment nuevo cada vez que se navega.

Se añadieron defensas en callbacks asincrónicos para evitar modificar vistas destruidas y se eliminó la carga duplicada inicial en Biblioteca/Pedidos. En Store se invalidan las peticiones al destruir la vista. No se modifican API, Swagger, identidad visual ni vulnerabilidades.

## Reproducción esperada
- Store → Biblioteca → Store → Biblioteca → Ver clave: no crashea.
- Store → Cuenta (sin sesión) → Login: se abre sin bloquear navegación.
- Cuenta autenticada → Store → Cuenta → Ingresar (tras cerrar sesión): no crashea.
- Cambiar de pestaña durante respuesta API: no debe actualizar una vista destruida.

Esta versión requiere compilación y prueba en Android Studio/Genymotion; la inspección estática no demuestra ausencia total de fallos.
