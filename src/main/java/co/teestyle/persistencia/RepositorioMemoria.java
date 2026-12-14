package co.teestyle.persistencia;

/** Repositorio que no escribe a disco. Se usa en las pruebas unitarias. */
public class RepositorioMemoria implements Repositorio {
    private BaseDatos guardada;
    private int guardados;

    @Override public BaseDatos cargar() { return guardada; }

    @Override public void guardar(BaseDatos db) { guardada = db; guardados++; }

    public int vecesGuardado() { return guardados; }
}
