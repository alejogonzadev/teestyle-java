package co.teestyle.persistencia;

/** Abstracción del almacenamiento. Permite cambiar el archivo JSON por una base de datos sin tocar los servicios. */
public interface Repositorio {
    /** Devuelve los datos guardados, o null si no hay nada guardado todavía. */
    BaseDatos cargar();

    void guardar(BaseDatos db);
}
