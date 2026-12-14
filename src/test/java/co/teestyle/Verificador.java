package co.teestyle;

import java.util.ArrayList;
import java.util.List;

/** Mini marco de pruebas (sin JUnit, para no depender de librerías externas). */
public class Verificador {
    public record Resultado(String id, String nombre, boolean aprobada, String detalle) { }

    @FunctionalInterface
    public interface CasoPrueba { String ejecutar() throws Exception; }

    private final List<Resultado> resultados = new ArrayList<>();

    /** Ejecuta un caso: si no lanza excepción, se aprueba y se muestra el detalle que devuelve. */
    public void caso(String id, String nombre, CasoPrueba c) {
        try {
            String detalle = c.ejecutar();
            resultados.add(new Resultado(id, nombre, true, detalle));
            System.out.println("  [OK] " + id + " — " + nombre + (detalle == null || detalle.isEmpty() ? "" : "\n      " + detalle));
        } catch (Throwable t) {
            resultados.add(new Resultado(id, nombre, false, String.valueOf(t.getMessage())));
            System.out.println("  [FALLA] " + id + " — " + nombre + "\n      FALLÓ: " + t.getMessage());
        }
    }

    public static void afirmar(boolean condicion, String mensaje) {
        if (!condicion) throw new AssertionError(mensaje);
    }

    public static void iguales(Object esperado, Object real, String que) {
        if (esperado == null ? real != null : !esperado.equals(real))
            throw new AssertionError(que + ": se esperaba " + esperado + " pero fue " + real);
    }

    public static void lanza(Class<? extends Throwable> tipo, Runnable r, String que) {
        try {
            r.run();
        } catch (Throwable t) {
            if (tipo.isInstance(t)) return;
            throw new AssertionError(que + ": lanzó " + t.getClass().getSimpleName() + " en vez de " + tipo.getSimpleName());
        }
        throw new AssertionError(que + ": no lanzó " + tipo.getSimpleName());
    }

    public List<Resultado> resultados() { return resultados; }

    public long fallidas() { return resultados.stream().filter(r -> !r.aprobada()).count(); }
}
