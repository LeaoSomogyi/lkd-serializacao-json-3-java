package br.com.leaosomogyi.lkd.serializacaojson.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;

import br.com.leaosomogyi.lkd.serializacaojson.shipping.ShippingOption;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * O classificador da peça 3 com exceções REAIS do Jackson 3 (geradas aqui, não copiadas), com as mesmas
 * features estritas da aplicação. O repo .NET tem o teste equivalente com as mensagens reais do STJ.
 */
class JsonErrorClassifierTest {

    private final JsonMapper strict = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build();

    record Item(String name, Integer stock) {
    }

    private Throwable errorFor(String json, Class<?> type) {
        Throwable error = catchThrowable(() -> strict.readValue(json, type));
        assertThat(error).as("o Jackson deveria recusar: %s", json).isNotNull();
        return error;
    }

    @Test
    void unknownProperty() {
        var c = JsonErrorClassifier.classify(errorFor("{\"name\":\"a\",\"stock\":1,\"color\":\"x\"}", Item.class));
        assertThat(c.reason()).isEqualTo(InvalidJsonReason.UNKNOWN_PROPERTY);
        assertThat(c.property()).isEqualTo("color");
    }

    @Test
    void duplicateProperty() {
        Throwable error = errorFor("{\"name\":\"a\",\"name\":\"b\",\"stock\":1}", Item.class);
        var c = JsonErrorClassifier.classify(error);
        assertThat(c.reason()).as(error.getMessage()).isEqualTo(InvalidJsonReason.DUPLICATE_PROPERTY);
        // melhor esforço: depende do texto da mensagem do parser
        assertThat(c.property()).as(error.getMessage()).isIn("name", null);
    }

    @Test
    void unknownAndMissingDiscriminator() {
        assertThat(JsonErrorClassifier.classify(errorFor("{\"type\":\"drone\"}", ShippingOption.class)).reason())
                .isEqualTo(InvalidJsonReason.UNKNOWN_TYPE);
        assertThat(JsonErrorClassifier.classify(errorFor("{\"days\":1}", ShippingOption.class)).reason())
                .isEqualTo(InvalidJsonReason.UNKNOWN_TYPE);
    }

    @Test
    void brokenJson() {
        var c = JsonErrorClassifier.classify(errorFor("{\"name\":", Item.class));
        assertThat(c.reason()).isEqualTo(InvalidJsonReason.MALFORMED);
        assertThat(c.property()).isNull();
    }

    @Test
    void looksThroughTheSpringWrapper() {
        // No MVC a exceção do Jackson chega embrulhada no HttpMessageNotReadableException
        Throwable jackson = errorFor("{\"name\":\"a\",\"stock\":1,\"color\":\"x\"}", Item.class);
        var wrapped = new HttpMessageNotReadableException("JSON parse error: " + jackson.getMessage(), jackson,
                new MockHttpInputMessage(new byte[0]));
        assertThat(JsonErrorClassifier.classify(wrapped).reason()).isEqualTo(InvalidJsonReason.UNKNOWN_PROPERTY);
    }
}
