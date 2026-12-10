package br.com.leaosomogyi.lkd.serializacaojson.json;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import br.com.leaosomogyi.lkd.serializacaojson.AbstractApplicationTest;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductRequest;
import br.com.leaosomogyi.lkd.serializacaojson.service.ShowcaseService;
import br.com.leaosomogyi.lkd.serializacaojson.vendor.VendorInfo;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

/**
 * O {@link JsonMapper} que o Spring Boot monta (o MESMO do Spring MVC), testado sem HTTP:
 * {@code application.yml} + {@code JsonConfig} + {@code @JacksonMixin}.
 */
class BootJsonMapperTest extends AbstractApplicationTest {

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private ShowcaseService showcaseService;

    @Test
    void mixInIsDetectedAndApplied() throws Exception {
        String json = jsonMapper.writeValueAsString(new VendorInfo("ACME Periféricos Ltda", "BR", "ACME-7781"));
        assertThat(json).contains("\"name\":\"ACME Periféricos Ltda\"")
                .contains("\"country\":\"BR\"")
                .doesNotContain("legalName")
                .doesNotContain("internalCode")
                .doesNotContain("ACME-7781");
    }

    @Test
    void nullsAreOmitted() throws Exception {
        String json = jsonMapper.writeValueAsString(showcaseService.showcase());
        assertThat(json).doesNotContain("discountPrice").doesNotContain("null");
    }

    @Test
    void unknownPropertiesFailAgain() {
        assertThatThrownBy(() -> jsonMapper.readValue(
                "{\"name\":\"a\",\"sku\":\"b\",\"price\":1,\"stock\":1,\"color\":\"x\"}", ProductRequest.class))
                .isInstanceOf(UnrecognizedPropertyException.class);
    }

    @Test
    void duplicatePropertiesFail() {
        assertThatThrownBy(() -> jsonMapper.readValue(
                "{\"name\":\"a\",\"name\":\"b\",\"sku\":\"b\",\"price\":1,\"stock\":1}", ProductRequest.class))
                .isInstanceOf(JacksonException.class)
                .satisfies(e -> assertThat(e.getMessage()).containsIgnoringCase("duplicate"));
    }

    @Test
    void readsTheDecimalWithItsScale() throws Exception {
        ProductRequest request = jsonMapper.readValue(
                "{\"name\":\"a\",\"sku\":\"b\",\"price\":199.90,\"stock\":1}", ProductRequest.class);
        assertThat(request.price()).isEqualTo(new BigDecimal("199.90")); // equals do BigDecimal compara a escala
    }
}
