package co.teestyle.persistencia;

import co.teestyle.util.Reloj;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Function;

/**
 * Unidad de trabajo. Todos los servicios acceden a los datos a través de esta clase:
 * <ul>
 *   <li>{@link #leer}: varias consultas pueden correr al mismo tiempo.</li>
 *   <li>{@link #escribir}: una sola operación de cambio a la vez; al terminar se guarda en el repositorio.</li>
 * </ul>
 * Así dos compras simultáneas nunca pueden tomar la misma unidad (prueba PC-01).
 */
public class ContextoDatos {
    private final Repositorio repositorio;
    private final Reloj reloj;
    private final ReentrantReadWriteLock candado = new ReentrantReadWriteLock(true);
    private BaseDatos db;

    public ContextoDatos(Repositorio repositorio, Reloj reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
        BaseDatos cargada = repositorio.cargar();
        if (cargada == null) {
            db = Semilla.crear(reloj.ahora());
            repositorio.guardar(db);
        } else {
            db = cargada;
        }
    }

    public <T> T leer(Function<BaseDatos, T> consulta) {
        candado.readLock().lock();
        try {
            return consulta.apply(db);
        } finally {
            candado.readLock().unlock();
        }
    }

    public <T> T escribir(Function<BaseDatos, T> operacion) {
        candado.writeLock().lock();
        try {
            T resultado = operacion.apply(db);
            repositorio.guardar(db);
            return resultado;
        } finally {
            candado.writeLock().unlock();
        }
    }

    /** Escritura que solo guarda si la operación informa que cambió algo. */
    public boolean escribirSiCambia(Function<BaseDatos, Boolean> operacion) {
        candado.writeLock().lock();
        try {
            boolean cambio = operacion.apply(db);
            if (cambio) repositorio.guardar(db);
            return cambio;
        } finally {
            candado.writeLock().unlock();
        }
    }

    /** Vuelve a los datos de demostración. */
    public void reiniciar() {
        candado.writeLock().lock();
        try {
            db = Semilla.crear(reloj.ahora());
            repositorio.guardar(db);
        } finally {
            candado.writeLock().unlock();
        }
    }

    public long ahora() { return reloj.ahora(); }
}
