package co.teestyle.web;

/** Acción que atiende una ruta. Se implementa con expresiones lambda en {@link RutasApi}. */
@FunctionalInterface
public interface Controlador {
    Respuesta atender(Solicitud s);
}
