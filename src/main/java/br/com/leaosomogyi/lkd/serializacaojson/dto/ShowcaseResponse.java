package br.com.leaosomogyi.lkd.serializacaojson.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Availability;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.ShippingOption;
import br.com.leaosomogyi.lkd.serializacaojson.vendor.VendorInfo;

/**
 * Peça 1: um objeto com um pouco de tudo, para mostrar a configuração global do serializador.
 * <p>
 * O que sai no JSON (e de onde vem):
 * <ul>
 *   <li>{@code name} com acento sem escape: padrão do Jackson (UTF-8 cru);</li>
 *   <li>{@code price} {@code 199.90}: {@link BigDecimal} mantém a escala;</li>
 *   <li>{@code discountPrice}: sempre {@code null}, então SOME ({@code spring.jackson.default-property-inclusion: non_null});</li>
 *   <li>{@code availability} {@code "LOW_STOCK"}: enum pelo nome (padrão);</li>
 *   <li>{@code createdAt}/{@code releaseDate}: ISO-8601 (padrão do Jackson 3, java.time embutido);</li>
 *   <li>{@code attributes}: {@code Map} vira objeto JSON ({@code LinkedHashMap} para ordem estável);</li>
 *   <li>{@code shipping}: lista polimórfica (peça 2), com {@code "type"} primeiro em cada item;</li>
 *   <li>{@code supplier}: classe "de terceiro" com mix-in (peça 4).</li>
 * </ul>
 */
public record ShowcaseResponse(
        String id,
        String name,
        String sku,
        BigDecimal price,
        BigDecimal discountPrice,
        Availability availability,
        Instant createdAt,
        LocalDate releaseDate,
        List<String> tags,
        Dimensions dimensions,
        Map<String, String> attributes,
        List<ShippingOption> shipping,
        VendorInfo supplier) {
}
