package shortener.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CodeGeneratorTest {

    @Test
    void generatesCodeOfConfiguredLength() {
        CodeGenerator gen = new CodeGenerator(8);
        assertEquals(8, gen.generate().length());
    }

    @Test
    void generatesOnlyBase62Chars() {
        CodeGenerator gen = new CodeGenerator(8);
        assertTrue(gen.generate().matches("[a-zA-Z0-9]+"));
    }

    @Test
    void generatesDifferentCodes() {
        CodeGenerator gen = new CodeGenerator(8);
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 200; i++) codes.add(gen.generate());
        assertEquals(200, codes.size(), "Ожидались уникальные коды");
    }

    @Test
    void rejectsNonPositiveLength() {
        assertThrows(IllegalArgumentException.class, () -> new CodeGenerator(0));
    }
}