package co.teestyle.util;

/** Fuente de la hora actual. Se inyecta para que las pruebas puedan controlar el tiempo. */
@FunctionalInterface
public interface Reloj {
    long ahora();

    Reloj DEL_SISTEMA = System::currentTimeMillis;
}
