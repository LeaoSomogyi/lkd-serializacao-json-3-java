package br.com.leaosomogyi.lkd.serializacaojson.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Availability;
import br.com.leaosomogyi.lkd.serializacaojson.dto.Dimensions;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ShowcaseResponse;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.ExpressShipping;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.PickupShipping;
import br.com.leaosomogyi.lkd.serializacaojson.vendor.VendorInfo;

/**
 * Peça 1: dados FIXOS (sem Mongo, sem relógio), para a resposta ser byte a byte previsível e o smoke test
 * poder comparar com o JSON do contrato. O repo .NET monta exatamente os mesmos valores.
 */
@Service
public class ShowcaseService {

    private static final ShowcaseResponse SHOWCASE = build();

    public ShowcaseResponse showcase() {
        return SHOWCASE;
    }

    private static ShowcaseResponse build() {
        // LinkedHashMap: ordem de inserção estável no JSON (Map.of não garante ordem)
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("layout", "ABNT2");
        attributes.put("switch", "brown");

        return new ShowcaseResponse(
                "665f1c2e8a1b2c3d4e5f6a7b",
                "Teclado mecânico",
                "KB-001",
                new BigDecimal("199.90"),       // escala 2: sai 199.90 (new BigDecimal(199.9) sairia 199.900000000000005...)
                null,                            // discountPrice: omitido (non_null)
                Availability.LOW_STOCK,
                Instant.parse("2026-12-11T12:00:00.123Z"),
                LocalDate.of(2026, 12, 11),
                List.of("periférico", "usb-c"),
                new Dimensions(44.5, 3.8, 13.2),
                attributes,
                List.of(new ExpressShipping(1, new BigDecimal("29.90")), new PickupShipping("SP-01")),
                new VendorInfo("ACME Periféricos Ltda", "BR", "ACME-7781"));
    }
}
