package co.teestyle.util;

/** Enumeraciones que se guardan y se envían con un código en minúsculas (por ejemplo "pendiente_pago"). */
public interface ConCodigo {
    String codigo();

    static <E extends Enum<E> & ConCodigo> E desdeCodigo(Class<E> tipo, String codigo) {
        for (E e : tipo.getEnumConstants()) if (e.codigo().equals(codigo)) return e;
        throw new IllegalArgumentException("Código desconocido para " + tipo.getSimpleName() + ": " + codigo);
    }
}
