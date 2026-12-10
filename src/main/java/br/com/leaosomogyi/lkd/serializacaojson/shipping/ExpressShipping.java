package br.com.leaosomogyi.lkd.serializacaojson.shipping;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/** Entrega expressa: {@code {"type":"express","days":1,"fee":29.90}}. */
public record ExpressShipping(
        @Schema(example = "1") int days,
        @Schema(example = "29.90") BigDecimal fee) implements ShippingOption {
}
