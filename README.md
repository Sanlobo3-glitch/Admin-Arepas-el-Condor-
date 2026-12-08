# Arepas El Cóndor — Panel administrativo

App Android (Kotlin + Jetpack Compose) para el propietario. Muestra todos los pedidos de
Supabase, permite cambiar su estado, asignar rutas (1 a 5) y exportarlos a Excel, Word y PDF.

Paquete: `com.arepaselcondor.admin` (independiente de la app del cliente).

## Funciones (versión 1.0.0)
- Inicio de sesión con correo y clave (solo usuarios activos de `admin_users`).
- Lista de pedidos, los más recientes primero; los pendientes se resaltan en amarillo.
- Se actualiza sola cada 30 segundos y con el botón "Actualizar".
- Filtros: Hoy, estado, ruta (Todas / Sin ruta / 1-5) y búsqueda por nombre, número, teléfono o barrio.
- Detalle: cliente, dirección, productos, total, cambio de estado, asignación de ruta y WhatsApp.
- Exportar (según los filtros activos, o un solo pedido desde el detalle):
  - Excel (.xlsx): hoja "Pedidos" y hoja "Productos".
  - Word (.docx): tabla resumen y detalle por pedido.
  - PDF: listo para imprimir.
  Los archivos se comparten con el menú de Android (WhatsApp, correo, Drive, Descargas...).

## Productos y fotos (versión 1.1.0)
- Pestaña "Productos": lista del menú agrupada por categoría, con foto, precio y estado.
- Editar nombre, categoría, forma de venta (unidad, paquete o libra), unidades por paquete, precio, orden y visibilidad.
- Agregar productos nuevos. Los productos no se borran: se ocultan, para conservar el historial de pedidos.
- Una foto por producto: se elige de la galería, se reduce a 900 px y se sube a Supabase Storage (bucket público `product-images`).
- Los cambios de precio solo afectan pedidos nuevos; cada pedido guarda el precio con el que se registró.
- SQL aplicado en Supabase: `docs/sql/`.

## Compilar en Termux
    cd ~/ArepasElCondorAdmin
    bash ./gradlew --no-daemon assembleDebug
    cp app/build/outputs/apk/debug/app-debug.apk /storage/emulated/0/Download/ArepasElCondorAdmin.apk

## Seguridad
- La app solo incluye la clave pública (publishable) de Supabase. Nunca incluir service_role ni sb_secret.
- El acceso lo controla RLS mediante la tabla `admin_users` (roles owner, admin, dispatcher, driver).
- No desactivar RLS. No modificar pedidos reales sin autorización.
