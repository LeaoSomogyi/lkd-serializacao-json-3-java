package br.com.leaosomogyi.lkd.serializacaojson.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonView;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;
import br.com.leaosomogyi.lkd.serializacaojson.json.Views;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Representação JSON de um produto: {@code { "id", "name", "sku", "price", "stock", "createdAt" }}.
 * <p>
 * Peça 4 (JSON Views): o MESMO record serve dois recortes.
 * <ul>
 *   <li>sem view ativa ({@code GET /api/products}, {@code /{id}}, {@code /stream}): tudo;</li>
 *   <li>{@code @JsonView(Views.Summary.class)} no método do controller ({@code GET /api/products/summary}):
 *       só {@code id}, {@code name} e {@code price}.</li>
 * </ul>
 * O {@code @JsonView} no componente do record vale para o campo e para o accessor gerado.
 * <p>
 * Formatos (padrão do Jackson 3, sem configuração): {@code price} ({@link BigDecimal}) sai com a escala
 * original ({@code 199.90}, não {@code 199.9}); {@code createdAt} ({@link Instant}) sai em ISO-8601 UTC ({@code ...Z}).
 */
public record ProductResponse(
        @JsonView(Views.Summary.class) @Schema(example = "665f1c2e8a1b2c3d4e5f6a7b") String id,
        @JsonView(Views.Summary.class) @Schema(example = "Teclado") String name,
        @JsonView(Views.Detail.class) @Schema(example = "KB-001") String sku,
        @JsonView(Views.Summary.class) @Schema(example = "199.90") BigDecimal price,
        @JsonView(Views.Detail.class) @Schema(example = "10") int stock,
        @JsonView(Views.Detail.class) Instant createdAt) {

    public static ProductResponse from(Product product) {
        return ProductMapper.toResponse(product);
    }
}
