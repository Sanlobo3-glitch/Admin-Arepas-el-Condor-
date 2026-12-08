# Arepas El Cóndor — aplicación administrativa

Aplicación Android de uso interno para que el propietario o personal autorizado administre pedidos y productos del negocio. Es independiente de la aplicación de clientes, aunque ambas utilizan el mismo proyecto Supabase.

## Documentación obligatoria

Antes de modificar, leer:
1. `CONTEXTO_PROYECTO_IA.md`
2. `docs/ESTADO_Y_HOJA_DE_RUTA.md`

Revisar también el código, `git status` y `git log`. La documentación describe funcionalidades conocidas; comprobar su estado actual antes de realizar cambios.

## Identidad

- Paquete: `com.arepaselcondor.admin`
- Carpeta: `~/ArepasElCondorAdmin`
- Repositorio: `Sanlobo3-glitch/Admin-Arepas-el-Condor-`
- Rama principal: `main`
- Backend: Supabase, proyecto `bznceibkjlkwuhwedckm`
- Tecnologías: Kotlin y Jetpack Compose.
- Desarrollo habitual: Android + Termux.

## Funcionalidades documentadas

- Inicio de sesión con correo y contraseña y validación de usuario activo en `public.admin_users`.
- Lista de pedidos, actualización manual y periódica (documentada cada 30 segundos).
- Filtros por fecha, estado, ruta y búsqueda por datos del cliente/pedido.
- Detalle de cliente, dirección, productos, cantidades y total.
- Cambio de estado, asignación de rutas numeradas del 1 al 5 y contacto por WhatsApp.
- Consulta y registro de abonos/pagos parciales y cálculo de saldo.
- Gestión de productos: nombre, categoría, precio, unidad, unidades por paquete, orden y visibilidad.
- Selección, compresión y carga de fotos de productos a Supabase Storage.
- Exportación de pedidos/productos a Excel, documentos Word y PDF.

## Archivos principales

- `MainActivity.kt`: navegación y flujo principal.
- `AdminApi.kt`: comunicación con Supabase.
- `ProductsScreen.kt`: gestión de productos.
- `app/build.gradle`: configuración Android.
- `docs/sql/01_order_payments.sql`: pagos y abonos.
- `docs/sql/02_product_images.sql`: fotos y Storage.

## Compilar desde Termux

```bash
cd ~/ArepasElCondorAdmin
bash ./gradlew --no-daemon assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk /storage/emulated/0/Download/ArepasElCondorAdmin.apk
```

## Seguridad

- Mantener RLS y verificar permisos en backend; ocultar botones no sustituye autorización.
- No incluir `service_role`, `sb_secret` ni credenciales privadas en APK o Git.
- No borrar productos asociados a historial; ocultar/desactivar.
- No editar ni eliminar abonos de producción fuera del procedimiento documentado de anulación.
- No modificar pedidos, pagos, productos o políticas reales sin autorización.
- No subir APK ni respaldos.

## Relación con la app de clientes

La app cliente vive en `~/ArepasElCondor`, paquete `com.arepaselcondor.app`, repositorio `Sanlobo3-glitch/Arepas-el-condor-`. Ambas comparten Supabase, pero tienen paquetes, repositorios, sesiones y flujos separados.
