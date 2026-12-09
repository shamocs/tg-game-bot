package rooms;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RoomCodeGenerator: формат кода и защита от коллизий")
class RoomCodeGeneratorTest {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final RoomCodeGenerator generator = new RoomCodeGenerator();

    // проверяет, что код всегда длиной 5 символов
    @Test
    void codeHasFixedLength() {
        for (int i = 0; i < 200; i++) {
            String code = generator.next(Set.of());
            assertEquals(5, code.length(), "код должен быть длиной 5: " + code);
        }
    }

    // проверяет, что код состоит только из разрешённых символов
    @Test
    void codeUsesOnlyAllowedAlphabet() {
        for (int i = 0; i < 200; i++) {
            String code = generator.next(Set.of());
            for (char c : code.toCharArray()) {
                assertTrue(ALPHABET.indexOf(c) >= 0,
                        "недопустимый символ '" + c + "' в коде " + code);
            }
        }
    }

    // проверяет отсутствие визуально похожих символов O, 0, I, 1
    @Test
    void codeHasNoAmbiguousCharacters() {
        for (int i = 0; i < 200; i++) {
            String code = generator.next(Set.of());
            assertFalse(code.contains("O"), "в коде не должно быть O: " + code);
            assertFalse(code.contains("0"), "в коде не должно быть 0: " + code);
            assertFalse(code.contains("I"), "в коде не должно быть I: " + code);
            assertFalse(code.contains("1"), "в коде не должно быть 1: " + code);
        }
    }

    // проверяет, что занятый код не возвращается повторно
    @Test
    void skipsTakenCode() {
        String taken = generator.next(Set.of());

        String code = generator.next(Set.of(taken));

        assertNotEquals(taken, code, "генератор не должен вернуть занятый код");
        assertEquals(5, code.length());
    }

    // проверяет работу при большом количестве занятых кодов
    @Test
    void skipsManyTakenCodes() {
        Set<String> taken = new HashSet<>();
        for (int i = 0; i < 500; i++) {
            taken.add(generator.next(taken));
        }

        String code = generator.next(taken);

        assertFalse(taken.contains(code), "код не должен повторять уже занятые");
        assertEquals(5, code.length());
    }

    // проверяет, что разные вызовы дают разные коды (на короткой серии)
    @Test
    void producesDifferentCodes() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            codes.add(generator.next(codes));
        }

        assertEquals(100, codes.size(), "все выданные коды должны быть уникальны");
    }
}
