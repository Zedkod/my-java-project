package shortener.core;

import java.security.SecureRandom;


    //Генерирует случайный Base62-код нужной длины..

public class CodeGenerator {

    private static final String ALPHABET =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private final SecureRandom random = new SecureRandom();
    private final int length;

    public CodeGenerator(int length) {
        if (length <= 0) throw new IllegalArgumentException("Длина кода должна быть > 0");
        this.length = length;
    }

    public String generate() {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}