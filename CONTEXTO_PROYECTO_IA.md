# Arepas El Cóndor — contexto técnico permanente (administración)

Última integración documental: 7 de diciembre de 2026. Confirmar siempre el código, Git y configuración real de Supabase antes de continuar.

## 1. Instrucciones para asistentes

1. Leer este documento y `docs/ESTADO_Y_HOJA_DE_RUTA.md`.
2. Revisar `git status`, `git log`, rama y remoto.
3. Leer el código real antes de editar.
4. No asumir permisos por etiquetas de rol: verificar RLS y autorización en backend.
5. No modificar pedidos, pagos, productos ni datos de producción sin autorización.
6. Crear respaldos antes de editar y preferir cambios pequeños.
7. No ejecutar SQL descrito como aplicado sin inspeccionar el estado real.
8. Compilar y probar; no afirmar resultados no comprobados.
9. Mantener separado el repositorio de clientes.
10. Actualizar documentación después de cada etapa.

## 2. Identidad y entorno

- Carpeta: `~/ArepasElCondorAdmin`
- Repositorio: `Sanlobo3-glitch/Admin-Arepas-el-Condor-`
- Rama principal: `main`
- Paquete: `com.arepaselcondor.admin`
- Kotlin + Jetpack Compose.
- Backend: Supabase.
- Proyecto Supabase: `bznceibkjlkwuhwedckm`
- Desarrollo: teléfono Android y Termux.

Compilar:

```bash
cd ~/ArepasElCondorAdmin
bash ./gradlew --no-daemon assembleDebug
```

APK:

`app/build/outputs/apk/debug/app-debug.apk`

Copiar a Descargas:

```bash
cp app/build/outputs/apk/debug/app-debug.apk /storage/emulated/0/Download/ArepasElCondorAdmin.apk
```

No cambiar Gradle, Android Gradle Plugin, Kotlin ni SDK sin una razón técnica y autorización.

## 3. Arquitectura y archivos principales

- `MainActivity.kt`: flujo principal, autenticación, pedidos, filtros y navegación.
- `AdminApi.kt`: comunicación con Supabase.
- `ProductsScreen.kt`: pantalla de productos.
- `app/build.gradle`: configuración del módulo.
- `docs/sql/01_order_payments.sql`: estructura/políticas de abonos.
- `docs/sql/02_product_images.sql`: columna de imagen, bucket y políticas.

Comprobar rutas y nombres reales antes de modificar. Los nombres aquí reflejan archivos conocidos en la versión revisada.

## 4. Inicio de sesión y roles

La app utiliza correo y contraseña y valida usuarios activos en `public.admin_users`.

Etiquetas de rol contempladas históricamente:
- `owner`
- `admin`
- `dispatcher`
- `driver`

No deducir permisos efectivos solo por el nombre del rol. Antes de habilitar o ejecutar una acción, inspeccionar:
- implementación de la app,
- políticas RLS,
- grants y funciones RPC,
- restricciones reales del backend.

La seguridad debe imponerse en Supabase, no solamente ocultando controles en la interfaz.

## 5. Gestión de pedidos

Funcionalidad documentada:
- Consulta de pedidos, más recientes primero.
- Resaltado visual de pedidos pendientes.
- Actualización automática documentada cada 30 segundos y botón de actualización manual.
- Filtros por fecha (incluido hoy), estado, ruta y búsqueda por nombre, número, teléfono o barrio.
- Detalle del pedido: cliente, dirección, productos, cantidades y total.
- Cambio de estado y asignación de ruta.
- Acceso a contacto por WhatsApp.

Rutas operativas conocidas: números del 1 al 5.

Verificar valores de estado reales, transiciones permitidas y autorización backend antes de añadir flujos o asumir que una transición es válida.

## 6. Pagos y abonos

El módulo documentado consulta y registra pagos parciales asociados a pedidos y calcula saldo.

Archivo:
`docs/sql/01_order_payments.sql`

El SQL describe `public.order_payments`, importes positivos, relación con pedidos mediante `ON DELETE RESTRICT`, timestamps y RLS. La documentación del proyecto indica que:
- anon no debe acceder a estas operaciones;
- lectura e inserción están restringidas a usuarios administrativos autorizados;
- la suma de abonos no debe superar el total del pedido;
- los abonos no se editan como registros ordinarios; el procedimiento previsto es anularlos.

**El archivo SQL indica que ya fue aplicado. No volver a ejecutarlo a ciegas.** Inspeccionar esquema, políticas, funciones y estado real de Supabase antes de cualquier cambio. No alterar pagos reales para pruebas.

## 7. Productos y catálogo compartido

La app permite crear y editar:
- nombre,
- categoría,
- unidad de venta (unidad, paquete o libra),
- unidades por paquete,
- precio,
- orden (`sort_order`),
- visibilidad/estado activo.

Los productos asociados a pedidos históricos no deben borrarse; preferir ocultar/desactivar para preservar referencias y trazabilidad.

La aplicación cliente consulta `public.products`; los cambios administrativos deben reflejarse en el catálogo del cliente sin reescribir los precios históricos guardados en pedidos.

## 8. Fotografías y Supabase Storage

Flujo documentado:
- Seleccionar imagen desde galería.
- Corregir orientación EXIF.
- Redimensionar a un máximo aproximado de 900 px.
- Comprimir a JPEG.
- Subir al bucket `product-images`.
- Guardar URL en `products.image_url`.

Archivo SQL:
`docs/sql/02_product_images.sql`

La documentación indica que la configuración de columna, bucket y políticas ya fue aplicada. No recrear bucket ni repetir políticas sin inspección previa. Verificar permisos de carga, reemplazo y lectura pública según la configuración real.

## 9. Exportaciones

La app documenta:
- Excel `.xlsx`: hojas de pedidos y productos.
- Word `.docx`: resumen y detalle.
- PDF: preparado para impresión/compartir.
- Exportación según filtros activos o de un pedido desde su detalle.
- Compartir mediante el menú de Android.

Al cambiar exportaciones, verificar contenido, filtros, totales, fechas, formato, caracteres en español y archivos generados. No afirmar que una exportación es correcta sin abrir/probar el resultado en el teléfono.

## 10. Seguridad y reglas de Supabase

- Mantener RLS activado.
- No incluir claves `service_role` ni `sb_secret` en la app.
- No imprimir tokens o credenciales en logs.
- No confiar en la interfaz como control de acceso único.
- Verificar políticas, grants y funciones para cada operación sensible.
- No modificar pedidos ni pagos reales sin autorización.
- No borrar productos asociados al historial.
- No ejecutar SQL ya aplicado sin comprobarlo.
- No subir APK, respaldos ni secretos a Git.

## 11. Relación con la app de clientes

Proyecto separado:
- Carpeta `~/ArepasElCondor`
- Repositorio `Sanlobo3-glitch/Arepas-el-condor-`
- Paquete `com.arepaselcondor.app`

Ambas aplicaciones usan el proyecto Supabase `bznceibkjlkwuhwedckm`. La app administrativa configura productos y gestiona pedidos; la app cliente consulta catálogo y crea pedidos. No copiar archivos, recursos, paquetes ni sesiones entre ellas.

## 12. Historial Git conocido

Referencia histórica conocida:
- `fa77f11`: productos, precios, productos nuevos y fotos.

Confirmar HEAD real con `git log --oneline -5`. No asumir que esta referencia es el commit actual.

## 13. Procedimiento Git seguro

Ejecutar desde `~/ArepasElCondorAdmin`:

```bash
cd ~/ArepasElCondorAdmin
git status --short
git log --oneline -5
```

Antes de publicar:
- Revisar los diffs.
- Agregar explícitamente solo archivos previstos.
- Excluir APK, respaldos, secretos y configuraciones locales.
- Ejecutar `git diff --check`.
- Revisar `git diff --cached --stat` y contenido preparado.
- Hacer commit y `git push origin main` solo tras revisión.
- Verificar `HEAD` y `origin/main`.

## 14. Forma de trabajo

El propietario trabaja desde Termux en Android:
- Dar comandos cortos y copiables.
- No pedir PC ni ADB.
- Trabajar paso a paso.
- Crear respaldos antes de editar.
- Esperar resultados de compilación y operaciones importantes.
- No afirmar que se ejecutó una acción si no se comprobó.
- No hacer cambios amplios ni modificar herramientas sin autorización.

La documentación es una guía de continuidad, no sustituye la inspección del código y del backend.

## 15. Prioridades generales

1. Confirmar estabilidad y consistencia de pedidos.
2. Verificar filtros, estados y rutas.
3. Revisar matriz de permisos por rol en backend.
4. Conciliar pagos/abonos y saldos con datos de prueba controlados.
5. Confirmar catálogo e imágenes desde la app cliente.
6. Validar exportaciones.
7. Ejecutar pruebas finales en el teléfono y preparar distribución.

Registrar al cerrar cada etapa: archivos modificados, pruebas realizadas, resultado de compilación, errores pendientes y siguiente tarea exacta.
