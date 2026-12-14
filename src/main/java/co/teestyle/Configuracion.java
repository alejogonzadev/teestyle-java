package co.teestyle;

/** Parámetros de arranque. Se leen de variables de entorno con valores por defecto. */
public record Configuracion(int puerto, String archivoDatos, String carpetaPublica, double reservaSegundos,
                            String secretoEventos, String usuarioAdmin, String claveAdmin, boolean modoPruebas) {

    public static Configuracion desdeEntorno() {
        return new Configuracion(
                Integer.parseInt(env("PORT", "8080")),
                env("ARCHIVO_DATOS", "datos/tienda.json"),
                env("CARPETA_PUBLICA", "public"),
                Double.parseDouble(env("RESERVA_SEGUNDOS", "900")),
                env("SECRETO_EVENTOS", "test_events_teestyle_demo"),
                env("ADMIN_USUARIO", "admin"),
                env("ADMIN_CLAVE", "teestyle2026"),
                "1".equals(env("MODO_PRUEBAS", "0")));
    }

    private static String env(String k, String porDefecto) {
        String v = System.getenv(k);
        return v == null || v.isBlank() ? porDefecto : v;
    }
}
