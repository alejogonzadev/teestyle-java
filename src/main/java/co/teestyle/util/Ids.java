package co.teestyle.util;

import java.security.SecureRandom;

/** Generador de identificadores cortos y legibles. */
public final class Ids {
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom AZAR = new SecureRandom();

    private Ids() { }

    public static String nuevo(String prefijo) {
        StringBuilder sb = new StringBuilder(prefijo);
        for (int i = 0; i < 9; i++) sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
        return sb.toString();
    }
}
