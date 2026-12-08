# Arepas El Cóndor — estado y hoja de ruta (administración)

Última integración documental: 7 de diciembre de 2026. Verificar cada estado contra código y backend antes de considerarlo vigente.

## 1. Estado funcional documentado

| Área | Estado documentado | Verificación pendiente |
|---|---|---|
| Inicio de sesión administrativo | Implementado | Expiración, cierre y errores |
| Validación de usuario activo | Implementada | Confirmar autorización backend |
| Lista y detalle de pedidos | Implementados | Comparar con Supabase |
| Actualización manual/periódica | Implementada | Confirmar intervalo real |
| Filtros | Implementados | Probar combinaciones |
| Estados y rutas 1–5 | Implementados | Verificar transiciones y persistencia |
| Contacto WhatsApp | Implementado | Probar apertura |
| Consulta/registro de abonos | Implementados según documentación | Conciliación y límites |
| Gestión de productos | Implementada | Verificar cambios y visibilidad |
| Fotos de productos | Implementadas según documentación | Probar Storage y políticas |
| Exportación Excel, Word y PDF | Implementada según documentación | Revisar archivos resultantes |

## 2. Pruebas prioritarias

1. **Autenticación:** inicio, cierre, expiración de sesión y usuario inactivo.
2. **Pedidos:** comparar lista, detalle, líneas, cantidades, precios, total y estado con Supabase.
3. **Actualización:** comprobar refresco manual y periódico y comportamiento ante desconexión.
4. **Filtros:** combinar fecha, estado, ruta y búsqueda; comprobar resultados vacíos y reinicio de filtros.
5. **Rutas:** asignar y cambiar rutas 1–5; confirmar persistencia y permisos.
6. **Estados:** validar transiciones permitidas y reflejo en la app cliente. No asumir estados no definidos en backend.
7. **Roles:** elaborar matriz de permisos efectiva para owner, admin, dispatcher y driver, contrastando UI, RLS, grants y RPC.
8. **Pagos:** probar suma, saldo, límites, métodos y procedimiento de anulación en entorno/datos de prueba autorizados. No modificar abonos reales.
9. **Productos:** crear/editar precio, categoría, unidad, unidades por paquete, orden y visibilidad. Confirmar que el cliente reciba los cambios.
10. **Imágenes:** probar selección, orientación, compresión, carga, reemplazo y visualización en cliente. Verificar políticas del bucket.
11. **Exportaciones:** probar filtros, totales, fechas, caracteres especiales, formato Excel/Word/PDF y compartir desde Android.
12. **Seguridad:** comprobar que no haya secretos en APK/Git y que RLS bloquee acciones no autorizadas.

## 3. Hoja de ruta

### Fase A — estabilidad de pedidos
**Estado: implementada según documentación; pruebas integrales pendientes.**
- Lista, detalle, filtros, actualización, estados y rutas.
- Confirmar coherencia con backend y app cliente.

### Fase B — autorización y roles
**Estado: requiere revisión formal.**
- Documentar permisos reales por rol.
- Verificar RLS, grants y funciones RPC.
- Confirmar que el backend rechace acciones no autorizadas, aunque se invoquen fuera de la interfaz.

### Fase C — pagos y abonos
**Estado: módulo documentado como implementado; conciliación pendiente.**
- Confirmar cálculo de total abonado y saldo.
- Verificar límite de abonos respecto al total del pedido.
- Respetar anulación en lugar de edición ordinaria.
- No reejecutar `docs/sql/01_order_payments.sql` sin inspección: el archivo indica que ya fue aplicado.

### Fase D — productos e imágenes
**Estado: módulo documentado como implementado; integración y regresión pendientes.**
- Confirmar creación/edición y ocultación.
- Preservar productos históricos.
- Verificar `products.image_url`, bucket `product-images` y políticas.
- Confirmar que la app cliente recibe catálogo, fotos, precios y visibilidad.
- No reejecutar `docs/sql/02_product_images.sql` sin inspección: el archivo indica que ya fue aplicado.

### Fase E — reportes y exportaciones
**Estado: exportaciones documentadas como implementadas; revisión de calidad pendiente.**
- Validar Excel, Word y PDF.
- Revisar totales, filtros, fechas, caracteres y presentación.
- Definir indicadores de negocio antes de ampliar reportes.

### Fase F — pruebas y distribución
**Estado: pendiente de validación final por versión.**
- Compilar desde Termux.
- Probar en teléfono real con cuentas/roles autorizados.
- Verificar permisos y comportamiento sin conexión.
- Preparar APK y procedimiento de actualización.
- Publicar documentación y código con revisión explícita.

## 4. Documentación SQL existente

- `docs/sql/01_order_payments.sql`: tabla, restricciones y políticas de pagos/abonos.
- `docs/sql/02_product_images.sql`: columna de imagen, bucket y políticas de Storage.

Ambos documentos indican que sus configuraciones ya fueron aplicadas. Confirmar estado real antes de volver a ejecutar cualquier SQL.

## 5. Registro de referencias

- `fa77f11`: referencia histórica de productos, precios, productos nuevos y fotografías.
- La documentación local y el código deben revisarse para conocer el HEAD real y el estado publicado.

## 6. Reglas para continuar

- No modificar pedidos, pagos ni productos reales sin autorización.
- No borrar productos vinculados a historial; ocultarlos.
- No editar abonos como si fueran registros ordinarios; respetar anulación documentada.
- No asumir permisos por etiquetas de rol.
- No desactivar RLS ni incluir secretos.
- No repetir SQL que consta como aplicado sin inspección.
- Crear respaldos, revisar diffs y ejecutar `git diff --check`.
- Agregar solo archivos previstos; nunca incluir APK o respaldos.
- No afirmar pruebas o compilaciones que no se hayan realizado.
- Actualizar este documento al cerrar cada fase.
