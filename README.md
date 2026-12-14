# TeeStyle Co. — Plataforma de comercio electrónico (Java)

Proyecto de software · Corporación Universitaria Iberoamericana · 2026
Autor: Alejandro González Taborda

Implementación en **Java 21** (programación orientada a objetos) del prototipo funcional de la tienda en línea
de TeeStyle Co.: catálogo con existencias en tiempo real, personalizador de camisetas, carrito con reserva de
15 minutos, pago en un simulador de pasarela y panel administrativo para el equipo.

El servidor no usa librerías externas: solo el JDK (`com.sun.net.httpserver`, `java.util.concurrent`, `java.security`).

## Requisitos

- JDK 17 o superior (probado con OpenJDK 21). Descarga: https://adoptium.net
- Un navegador actualizado.

## Compilar, ejecutar y probar

| Acción | Windows | macOS / Linux |
|---|---|---|
| Compilar | `compilar.bat` | `./compilar.sh` |
| Ejecutar la tienda | `ejecutar.bat` | `./ejecutar.sh` |
| Ejecutar las pruebas | `probar.bat` | `./probar.sh` |

Luego abrir:

- Tienda: http://localhost:8080
- Panel del equipo: http://localhost:8080/admin.html — usuario `admin`, clave `teestyle2026`

Compilación manual, sin scripts:

    javac -encoding UTF-8 -d build $(find src -name "*.java")
    java -cp build co.teestyle.Main

### Datos de prueba

| Qué | Valor |
|---|---|
| Tarjeta aprobada | 4242 4242 4242 4242 |
| Tarjeta rechazada | 4111 1111 1111 1111 |
| PSE / Nequi | se elige en pantalla si sale aprobado o rechazado |

### Variables de entorno (opcionales)

| Variable | Por defecto | Uso |
|---|---|---|
| `PORT` | 8080 | Puerto del servidor |
| `ARCHIVO_DATOS` | datos/tienda.json | Archivo donde se guardan los datos |
| `RESERVA_SEGUNDOS` | 900 | Duración de la reserva del carrito |
| `ADMIN_USUARIO` / `ADMIN_CLAVE` | admin / teestyle2026 | Acceso al panel |
| `SECRETO_EVENTOS` | test_events_teestyle_demo | Secreto para firmar los eventos de pago |
| `MODO_PRUEBAS` | 0 | 1 habilita rutas auxiliares de prueba (no usar en producción) |

## Estructura

    src/main/java/co/teestyle/
    ├── Main.java, Aplicacion.java, Configuracion.java   arranque e inyección de dependencias
    ├── modelo/        entidades: ItemInventario (abstracta), VarianteProducto, PrendaLisa, Producto,
    │                  Carrito, LineaCarrito (abstracta), LineaProducto, LineaPersonalizada, Pedido, Pago,
    │                  Cliente, enumeraciones de estado
    ├── servicio/      casos de uso: CarritoService, PedidoService, PagoService, AdminService,
    │                  ReporteService, InventarioService
    ├── pasarela/      PasarelaPagos (interfaz), PasarelaSandbox, FirmaEventos (SHA-256), EventoPago
    ├── persistencia/  ContextoDatos (unidad de trabajo con candado), Repositorio (interfaz),
    │                  RepositorioArchivoJson, RepositorioMemoria, BaseDatos, Semilla
    ├── web/           ManejadorApi, RutasApi, Ruta, Controlador, ManejadorArchivos
    ├── excepciones/   NegocioException, SinExistenciasException
    └── util/          Json, JsonSerializable, ConCodigo, Reloj, Ids
    src/test/java/co/teestyle/   PruebasUnitarias, PruebasAceptacion, Verificador, EjecutarPruebas
    public/                      pantallas (HTML, CSS, JavaScript)
    docs/                        documentos del proyecto (PDF) y diagramas

## Pruebas

`probar.sh` / `probar.bat` ejecuta 12 pruebas unitarias y 6 de aceptación por HTTP, entre ellas la prueba de
concurrencia PC-01: 50 hilos compran al mismo tiempo 10 unidades y el sistema debe vender exactamente 10.
Resultado esperado: `18 de 18 pruebas aprobadas`. El detalle queda en `pruebas/resultado-pruebas.json`.

## Repositorio

https://github.com/alejogonzadev/teestyle-java

## Documentos

En `docs/` están la formulación del proyecto (Actividad 2, corregida), el prototipo funcional (Actividad 4)
y el documento final con el manual técnico (Actividad 6).
