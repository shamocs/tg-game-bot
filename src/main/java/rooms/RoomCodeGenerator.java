package rooms;

import java.security.SecureRandom;
import java.util.Set;

/**
 * Генератор кодов комнат.
 * Алфавит без визуально похожих символов: O, 0, I, 1.
 */
public final class RoomCodeGenerator {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 5;

    private final SecureRandom random = new SecureRandom();

    /**
     * Возвращает код, которого нет в taken.
     */
    public String next(Set<String> taken) {
        String code;
        do {
            code = randomCode();
        } while (taken.contains(code));
        return code;
    }

    /** Собирает один случайный код длиной LENGTH. */
    private String randomCode() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
