package br.com.leaosomogyi.lkd.serializacaojson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * As 5 peças com o contexto inteiro (sem Mongo).
 * <p>
 * Corpos lidos com {@code getContentAsString(UTF_8)}: o {@code application/json} sai sem {@code charset} e o
 * {@code MockHttpServletResponse} decodificaria em ISO-8859-1 (o "mecânico" viraria lixo SÓ no teste).
 */
class JsonApiTest extends AbstractApplicationTest {

    private static final String API_KEY = "lkd-demo-key";

    /** O JSON do contrato (o mesmo do smoke test). */
    private static final String EXPECTED_SHOWCASE = """
            {"id":"665f1c2e8a1b2c3d4e5f6a7b","name":"Teclado mecânico","sku":"KB-001","price":199.90,\
            "availability":"LOW_STOCK","createdAt":"2026-12-11T12:00:00.123Z","releaseDate":"2026-12-11",\
            "tags":["periférico","usb-c"],"dimensions":{"widthCm":44.5,"heightCm":3.8,"depthCm":13.2},\
            "attributes":{"layout":"ABNT2","switch":"brown"},\
            "shipping":[{"type":"express","days":1,"fee":29.90},{"type":"pickup","storeCode":"SP-01"}],\
            "supplier":{"name":"ACME Periféricos Ltda","country":"BR"}}""";

    /** Mapper "neutro" só para comparar árvores JSON (igualdade semântica, como o jq do smoke). */
    private static final JsonMapper TREE = JsonMapper.builder().build();

    private static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String newProduct(String price) {
        Product product = new Product("Teclado", "KB-001", new BigDecimal(price), 10,
                Instant.parse("2026-12-11T12:00:00.123Z"));
        return mongoProductRepository.insert(product).getId();
    }

    private ResultActions postProduct(String json) throws Exception {
        return mvc.perform(post("/api/products")
                .header("X-Api-Key", API_KEY)
                .header("X-Correlation-Id", "strict-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions quote(String json) throws Exception {
        return mvc.perform(post("/api/json/shipping/quote")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    // ------------------------------------------------------------------ Peça 1: showcase

    @Test
    void showcaseMatchesTheContract() throws Exception {
        MvcResult result = mvc.perform(get("/api/json/showcase").header("X-Correlation-Id", "smoke-123"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string("X-Correlation-Id", "smoke-123"))
                .andReturn();
        String json = body(result);

        JsonNode actual = TREE.readTree(json);
        JsonNode expected = TREE.readTree(EXPECTED_SHOWCASE);
        // (Object): o JsonNode é Iterable e o AssertJ escolheria o assert de coleção
        assertThat((Object) actual).as(json).isEqualTo(expected);

        // Os mesmos trechos "crus" que o smoke confere
        assertThat(json).contains("\"name\":\"Teclado mecânico\"");       // acento sem escape
        assertThat(json).contains("\"availability\":\"LOW_STOCK\"");     // enum pelo nome
        assertThat(json).doesNotContain("discountPrice");                // null omitido
        assertThat(json).doesNotContain("legalName").doesNotContain("internalCode"); // mix-in
        assertThat(json).contains("{\"type\":\"express\"");              // discriminador primeiro
        assertThat(json).contains("\"price\":199.90");                    // escala do BigDecimal
        assertThat(json).contains("\"fee\":29.90");
        assertThat(json).doesNotContain("\n");                             // compacto
    }

    // ------------------------------------------------------------------ Peça 2: polimorfismo

    @Test
    void quoteExpress() throws Exception {
        quote("{\"type\":\"express\",\"days\":1,\"fee\":29.90}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.option.type").value("express"))
                .andExpect(jsonPath("$.option.days").value(1))
                .andExpect(jsonPath("$.summary").value("express: 1 dia(s), frete 29.90"));
    }

    @Test
    void quoteAcceptsTheDiscriminatorOutOfOrderAndWritesItFirst() throws Exception {
        String json = body(quote("{\"days\":2,\"fee\":19.9,\"type\":\"express\"}")
                .andExpect(status().isOk())
                .andReturn());

        assertThat(JsonPath.<String>read(json, "$.summary")).isEqualTo("express: 2 dia(s), frete 19.90");
        assertThat(json).contains("\"option\":{\"type\":\"express\"");
    }

    @Test
    void quotePickup() throws Exception {
        quote("{\"type\":\"pickup\",\"storeCode\":\"SP-01\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.option.type").value("pickup"))
                .andExpect(jsonPath("$.option.storeCode").value("SP-01"))
                .andExpect(jsonPath("$.summary").value("pickup: loja SP-01"));
    }

    @Test
    void unknownDiscriminatorIs400UnknownType() throws Exception {
        quote("{\"type\":\"drone\",\"days\":1}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://tools.ietf.org/html/rfc9110#section-15.5.1"))
                .andExpect(jsonPath("$.title").value("Invalid JSON"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("The request body is not valid JSON for this endpoint."))
                .andExpect(jsonPath("$.instance").value("/api/json/shipping/quote"))
                .andExpect(jsonPath("$.reason").value("unknown-type"))
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void missingDiscriminatorIs400UnknownType() throws Exception {
        quote("{\"days\":1,\"fee\":10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid JSON"))
                .andExpect(jsonPath("$.reason").value("unknown-type"));
    }

    @Test
    void unknownPropertyInsideASubtypeIs400UnknownProperty() throws Exception {
        quote("{\"type\":\"pickup\",\"storeCode\":\"SP-01\",\"color\":\"azul\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("unknown-property"))
                .andExpect(jsonPath("$.property").value("color"));
    }

    // ------------------------------------------------------------------ Peça 3: entrada estrita

    @Test
    void unknownPropertyIs400WithReasonAndProperty() throws Exception {
        postProduct("{\"name\":\"Teclado\",\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10,\"color\":\"preto\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://tools.ietf.org/html/rfc9110#section-15.5.1"))
                .andExpect(jsonPath("$.title").value("Invalid JSON"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("The request body is not valid JSON for this endpoint."))
                .andExpect(jsonPath("$.instance").value("/api/products"))
                .andExpect(jsonPath("$.reason").value("unknown-property"))
                .andExpect(jsonPath("$.property").value("color"))
                .andExpect(jsonPath("$.correlationId").value("strict-1"));
    }

    /**
     * {@code property} NÃO é conferido aqui: a propriedade duplicada só aparece no TEXTO da exceção do parser
     * (não há getter), e o formato da mensagem pode mudar entre versões do Jackson. Ver JsonErrorClassifier.
     */
    @Test
    void duplicatePropertyIs400DuplicateProperty() throws Exception {
        postProduct("{\"name\":\"Teclado\",\"name\":\"Mouse\",\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid JSON"))
                .andExpect(jsonPath("$.reason").value("duplicate-property"))
                .andExpect(jsonPath("$.correlationId").value("strict-1"));
    }

    @Test
    void brokenJsonIs400Malformed() throws Exception {
        postProduct("{\"name\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid JSON"))
                .andExpect(jsonPath("$.reason").value("malformed"))
                .andExpect(jsonPath("$.property").doesNotExist());
    }

    @Test
    void strictInputAlsoAppliesToPut() throws Exception {
        String id = newProduct("199.90");
        mvc.perform(put("/api/products/{id}", id)
                        .header("X-Api-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Teclado\",\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10,\"color\":\"preto\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("unknown-property"));
    }

    @Test
    void validJsonWithInvalidValuesIsStillTheValidation400() throws Exception {
        postProduct("{\"name\":null,\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("One or more validation errors occurred."))
                .andExpect(jsonPath("$.errors.name[0]").value("name is required"))
                .andExpect(jsonPath("$.reason").doesNotExist());
    }

    // ------------------------------------------------------------------ CRUD: escala do decimal

    @Test
    void createdProductKeepsThePriceScale() throws Exception {
        MvcResult created = postProduct("{\"name\":\"Teclado\",\"sku\":\"KB-001\",\"price\":199.90,\"stock\":10}")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        String id = JsonPath.read(body(created), "$.id");

        String json = body(mvc.perform(get("/api/products/{id}", id)).andExpect(status().isOk()).andReturn());
        assertThat(json).contains("\"price\":199.90");
        assertThat(JsonPath.<String>read(json, "$.createdAt")).endsWith("Z");
    }

    // ------------------------------------------------------------------ Peça 4: JSON View

    @Test
    void summaryUsesTheViewWithOnlyThreeKeys() throws Exception {
        String id = newProduct("49.90");

        String json = body(mvc.perform(get("/api/products/summary").param("limit", "1000"))
                .andExpect(status().isOk())
                .andReturn());

        List<Map<String, Object>> items = JsonPath.read(json, "$");
        assertThat(items).isNotEmpty();
        assertThat(items).allSatisfy(item -> assertThat(item.keySet()).containsExactly("id", "name", "price"));
        assertThat(items).anySatisfy(item -> assertThat(item.get("id")).isEqualTo(id));
        assertThat(json).contains("\"price\":49.90");
    }

    @Test
    void summaryRouteWinsOverTheIdRoute() throws Exception {
        mvc.perform(get("/api/products/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void fullListAndGetByIdStillHaveEverything() throws Exception {
        String id = newProduct("10.00");
        mvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.createdAt").value("2026-12-11T12:00:00.123Z"));
    }

    // ------------------------------------------------------------------ Peça 5: streaming

    private String stream(String limit) throws Exception {
        MvcResult started = mvc.perform(get("/api/products/stream").param("limit", limit))
                .andExpect(request().asyncStarted())
                .andReturn();
        MvcResult finished = mvc.perform(asyncDispatch(started))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        return body(finished);
    }

    @Test
    void streamWritesTheFullObjectsAndClosesTheCursor() throws Exception {
        String id = newProduct("199.90");

        String json = stream("1000");

        List<Map<String, Object>> items = JsonPath.read(json, "$");
        assertThat(items).allSatisfy(item -> assertThat(item.keySet())
                .containsExactlyInAnyOrder("id", "name", "sku", "price", "stock", "createdAt"));
        assertThat(items).anySatisfy(item -> {
            assertThat(item.get("id")).isEqualTo(id);
            assertThat(item.get("sku")).isEqualTo("KB-001");
            assertThat(item.get("stock")).isEqualTo(10);
        });
        assertThat(json).contains("\"price\":199.90");
        // O try-with-resources do controller fechou o stream (no Mongo: o cursor)
        assertThat(repository().openStreams()).isZero();
    }

    @Test
    void streamRespectsAndClampsTheLimit() throws Exception {
        newProduct("1.00");
        newProduct("2.00");

        assertThat(JsonPath.<List<Object>>read(stream("1"), "$")).hasSize(1);
        assertThat(JsonPath.<List<Object>>read(stream("0"), "$")).hasSize(1);  // ajustado para 1
        assertThat(JsonPath.<List<Object>>read(stream("2"), "$")).hasSize(2);
        assertThat(repository().openStreams()).isZero();
    }

    @Test
    void streamIsInIdOrder() throws Exception {
        newProduct("1.00");
        newProduct("2.00");

        List<String> ids = JsonPath.read(stream("1000"), "$[*].id");
        assertThat(ids).isSorted();
    }
}
