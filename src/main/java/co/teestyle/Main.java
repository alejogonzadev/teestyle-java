package co.teestyle;

import co.teestyle.persistencia.RepositorioArchivoJson;
import co.teestyle.util.Reloj;

import java.nio.file.Path;

/** Punto de entrada: java -cp build co.teestyle.Main */
public class Main {
    public static void main(String[] args) throws Exception {
        Configuracion cfg = Configuracion.desdeEntorno();
        Aplicacion app = new Aplicacion(cfg, new RepositorioArchivoJson(Path.of(cfg.archivoDatos())), Reloj.DEL_SISTEMA);
        app.iniciar();
        Runtime.getRuntime().addShutdownHook(new Thread(app::detener));
        System.out.println();
        System.out.println("  TeeStyle Co. — plataforma de comercio electrónico (Java " + Runtime.version().feature() + ")");
        System.out.println("  Tienda:  http://localhost:" + app.puerto());
        System.out.println("  Panel:   http://localhost:" + app.puerto() + "/admin.html  (usuario: " + cfg.usuarioAdmin() + ")");
        System.out.println("  Ctrl + C para detener.");
        System.out.println();
    }
}
