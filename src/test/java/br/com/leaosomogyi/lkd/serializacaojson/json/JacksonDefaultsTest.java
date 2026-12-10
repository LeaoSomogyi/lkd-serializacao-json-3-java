package br.com.leaosomogyi.lkd.serializacaojson.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Availability;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Os padrões do Jackson 3 PURO (sem Spring, sem configuração) que o post cita.
 * <p>
 * É o contraponto do teste do .NET que prova que, sem configurar, o System.Text.Json escreve enum como número
 * e escapa o acento. Aqui, sem configurar nada, já sai o que a API quer.
 */
class JacksonDefaultsTest {

    private final JsonMapper plain = JsonMapper.builder().build();

    record Person(String name) {
    }

    @Test
    void javaTimeIsBuiltInAndWritesIso8601() throws Exception {
        // Jackson 2 precisava do módulo jackson-datatype-jsr310 e escrevia timestamp numérico por padrão
        assertThat(plain.writeValueAsString(Instant.parse("2026-12-11T12:00:00.123Z")))
                .isEqualTo("\"2026-12-11T12:00:00.123Z\"");
        assertThat(plain.writeValueAsString(LocalDate.of(2026, 12, 11))).isEqualTo("\"2026-12-11\"");
    }

    @Test
    void enumIsWrittenByName() throws Exception {
        assertThat(plain.writeValueAsString(Availability.LOW_STOCK)).isEqualTo("\"LOW_STOCK\"");
    }

    @Test
    void nonAsciiIsNotEscaped() throws Exception {
        assertThat(plain.writeValueAsString("Teclado mecânico")).isEqualTo("\"Teclado mecânico\"");
    }

    @Test
    void bigDecimalKeepsItsScale() throws Exception {
        assertThat(plain.writeValueAsString(new BigDecimal("199.90"))).isEqualTo("199.90");
    }

    @Test
    void plainJacksonFailsOnUnknownProperties() {
        // O Jackson puro já é estrito aqui; quem afrouxa é o Spring Boot (por isso o application.yml religa)
        assertThatThrownBy(() -> plain.readValue("{\"name\":\"a\",\"color\":\"x\"}", Person.class))
                .isInstanceOf(UnrecognizedPropertyException.class);
    }

    @Test
    void plainJacksonAcceptsDuplicatesAndTheLastOneWins() throws Exception {
        // Sem STRICT_DUPLICATE_DETECTION, a duplicada passa calada (no .NET, até o 10, também passava)
        assertThat(plain.readTree("{\"a\":1,\"a\":2}").toString()).isEqualTo("{\"a\":2}");
    }
}
