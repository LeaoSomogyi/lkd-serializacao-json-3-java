package br.com.leaosomogyi.lkd.serializacaojson.shipping;

import io.swagger.v3.oas.annotations.media.Schema;

/** Retirada na loja: {@code {"type":"pickup","storeCode":"SP-01"}}. */
public record PickupShipping(
        @Schema(example = "SP-01") String storeCode) implements ShippingOption {
}
