package com.itsm.sistemaventas.security;

import org.mindrot.jbcrypt.BCrypt;

import java.util.regex.Pattern;

/**
 * Cifrado de contraseñas con BCrypt.
 * <p>
 * Las contraseñas nunca se guardan en texto plano: en users.password se almacena el hash de
 * 60 caracteres ($2a$12$...), que incluye su propia sal. El hash no se puede revertir, solo comparar.
 */
public final class PasswordHasher {

    /** Costo del algoritmo (2^COST rondas): cada +1 duplica el tiempo de cálculo. */
    private static final int COST = 12;

    /** Formato de un hash BCrypt: "$2a$" + costo (2 dígitos) + "$" + 53 caracteres de sal y hash. */
    private static final Pattern BCRYPT_FORMAT = Pattern.compile("^\\$2a\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    private PasswordHasher() {
    }

    /** Devuelve el hash BCrypt de la contraseña, con una sal aleatoria nueva. */
    public static String hash(String plainPassword) {
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(COST));
    }

    /** ¿La contraseña escrita corresponde al hash guardado? Si lo guardado no es un hash, devuelve false. */
    public static boolean verify(String plainPassword, String storedHash) {
        return plainPassword != null && isHashed(storedHash) && BCrypt.checkpw(plainPassword, storedHash);
    }

    /** ¿El valor ya es un hash BCrypt (y no una contraseña en texto plano)? */
    public static boolean isHashed(String value) {
        return value != null && BCRYPT_FORMAT.matcher(value).matches();
    }
}