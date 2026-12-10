package br.com.leaosomogyi.lkd.serializacaojson.controller;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.fasterxml.jackson.annotation.JsonView;

import br.com.leaosomogyi.lkd.serializacaojson.config.OpenApiConfig;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductRequest;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductResponse;
import br.com.leaosomogyi.lkd.serializacaojson.json.Views;
import br.com.leaosomogyi.lkd.serializacaojson.service.ProductService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.json.JsonMapper;

/**
 * CRUD do catálogo + as peças 4 (JSON View) e 5 (streaming).
 * <p>
 * As rotas literais {@code /summary} e {@code /stream} ganham de {@code /{id}}: o Spring MVC prefere o padrão
 * mais específico (sem variável).
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private static final String LIMIT_DESCRIPTION = "Máximo de produtos (padrão 100, ajustado para o intervalo [1, 1000]). Ordem por _id.";

    private final ProductService service;
    private final JsonMapper jsonMapper;

    /**
     * O {@link JsonMapper} injetado é o MESMO do conversor HTTP do Spring MVC (bean do Boot): o streaming
     * herda toda a configuração global ({@code spring.jackson.*} + {@code JsonConfig}).
     */
    public ProductController(ProductService service, JsonMapper jsonMapper) {
        this.service = service;
        this.jsonMapper = jsonMapper;
    }

    @GetMapping
    public List<ProductResponse> list() {
        return service.findAll();
    }

    /**
     * Peça 4: o MESMO {@link ProductResponse}, recortado pela view {@code Summary} ({@code id}, {@code name},
     * {@code price}). Uma anotação; o Spring MVC repassa a view ao Jackson na hora de escrever.
     * <p>
     * Equivalente .NET (à mão): atributo {@code [JsonView]} + modifier do resolver + filtro {@code [ProducesJsonView]}.
     */
    @GetMapping("/summary")
    @JsonView(Views.Summary.class)
    public List<ProductResponse> summary(
            @Parameter(description = LIMIT_DESCRIPTION) @RequestParam(name = "limit", required = false) Integer limit) {
        return service.summary(limit);
    }

    /**
     * Peça 5 (à mão no Spring): array JSON escrito item a item, direto do cursor do Mongo.
     * <ul>
     *   <li>{@link StreamingResponseBody}: o MVC libera a thread do Tomcat e roda este lambda numa thread do
     *       executor async. Consequências: o MDC (correlation id nos logs) não vem junto, e um erro DEPOIS do
     *       primeiro byte não vira ProblemDetail (o status 200 já foi). No .NET é igual.</li>
     *   <li>{@code try-with-resources} no {@code Stream} (segura o cursor) e no {@link JsonGenerator}.</li>
     *   <li>Por que não devolver {@code Stream<ProductResponse>} direto: o Jackson até serializa, mas NINGUÉM
     *       fecha o stream, e o cursor fica aberto no servidor.</li>
     * </ul>
     * Equivalente .NET (pronto): a action devolve {@code IAsyncEnumerable<ProductResponse>} e pronto.
     */
    @GetMapping("/stream")
    @ApiResponse(responseCode = "200", description = "OK (array escrito em streaming)",
            content = @Content(mediaType = "application/json",
                    array = @ArraySchema(schema = @Schema(implementation = ProductResponse.class))))
    public ResponseEntity<StreamingResponseBody> stream(
            @Parameter(description = LIMIT_DESCRIPTION) @RequestParam(name = "limit", required = false) Integer limit) {

        StreamingResponseBody body = out -> {
            // O stream só é aberto AQUI, na thread que escreve: nada de cursor aberto esperando na fila.
            try (Stream<ProductResponse> products = service.stream(limit);
                 JsonGenerator generator = jsonMapper.createGenerator(new NonClosingOutputStream(out))) {
                generator.writeStartArray();
                products.forEach(generator::writePOJO);   // cada item passa pelo mesmo JsonMapper do MVC
                generator.writeEndArray();
            }
        };
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable("id") String id) {
        return service.findById(id);
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ProductResponse update(@PathVariable("id") String id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "No Content")
    @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME)
    public ResponseEntity<Void> delete(@PathVariable("id") String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Fechar o {@link JsonGenerator} fecharia também o stream da resposta (o Jackson fecha o "alvo" por
     * padrão). Quem cuida do stream da resposta é o Spring MVC, então o generator recebe esta casca, que
     * transforma o {@code close()} em {@code flush()}.
     */
    private static final class NonClosingOutputStream extends FilterOutputStream {

        NonClosingOutputStream(OutputStream out) {
            super(out);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len); // o FilterOutputStream escreveria byte a byte
        }

        @Override
        public void close() throws IOException {
            out.flush();
        }
    }
}
