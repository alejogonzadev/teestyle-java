package co.teestyle;

import co.teestyle.pasarela.FirmaEventos;
import co.teestyle.pasarela.PasarelaSandbox;
import co.teestyle.persistencia.ContextoDatos;
import co.teestyle.persistencia.Repositorio;
import co.teestyle.servicio.AdminService;
import co.teestyle.servicio.CarritoService;
import co.teestyle.servicio.InventarioService;
import co.teestyle.servicio.PagoService;
import co.teestyle.servicio.PedidoService;
import co.teestyle.servicio.ReporteService;
import co.teestyle.util.Reloj;
import co.teestyle.web.ManejadorApi;
import co.teestyle.web.ManejadorArchivos;
import co.teestyle.web.RutasApi;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Raíz de composición: crea los objetos y los conecta (inyección de dependencias manual).
 * Se usa desde {@link Main} y desde las pruebas de aceptación.
 */
public class Aplicacion {
    private final HttpServer servidor;
    private final ExecutorService hilos;
    private final ScheduledExecutorService barrido;
    private final ContextoDatos ctx;

    public Aplicacion(Configuracion cfg, Repositorio repositorio, Reloj reloj) throws IOException {
        long reservaMs = (long) (cfg.reservaSegundos() * 1000);
        ctx = new ContextoDatos(repositorio, reloj);
        InventarioService inventario = new InventarioService();
        CarritoService carritos = new CarritoService(ctx, inventario, reservaMs);
        PedidoService pedidos = new PedidoService(ctx, reservaMs);
        PagoService pagos = new PagoService(ctx, inventario, carritos, new PasarelaSandbox(), new FirmaEventos(cfg.secretoEventos()));
        AdminService admin = new AdminService(ctx, inventario, cfg.usuarioAdmin(), cfg.claveAdmin());
        ReporteService reportes = new ReporteService(ctx);
        RutasApi rutas = new RutasApi(ctx, carritos, pedidos, pagos, admin, reportes, cfg.modoPruebas());

        servidor = HttpServer.create(new InetSocketAddress(cfg.puerto()), 0);
        servidor.createContext("/api/", new ManejadorApi(rutas, admin, carritos));
        servidor.createContext("/", new ManejadorArchivos(Path.of(cfg.carpetaPublica())));
        hilos = Executors.newFixedThreadPool(16); // atiende varias peticiones al mismo tiempo
        servidor.setExecutor(hilos);

        barrido = Executors.newSingleThreadScheduledExecutor();
        long cada = Math.max(1, Math.min(10, (long) cfg.reservaSegundos() / 4));
        barrido.scheduleAtFixedRate(carritos::barrer, cada, cada, TimeUnit.SECONDS);
    }

    public void iniciar() { servidor.start(); }

    public void detener() {
        servidor.stop(0);
        hilos.shutdownNow();
        barrido.shutdownNow();
    }

    public int puerto() { return servidor.getAddress().getPort(); }
}
