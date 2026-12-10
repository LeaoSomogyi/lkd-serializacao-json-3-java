package br.com.leaosomogyi.lkd.serializacaojson.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.leaosomogyi.lkd.serializacaojson.dto.ShowcaseResponse;
import br.com.leaosomogyi.lkd.serializacaojson.service.ShowcaseService;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.QuoteResponse;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.ShippingOption;
import br.com.leaosomogyi.lkd.serializacaojson.shipping.ShippingService;

/**
 * Endpoints didáticos do serializador (sem Mongo).
 * <ul>
 *   <li>{@code GET /api/json/showcase}: peça 1 (configuração global) com o mix-in (peça 4) e o polimorfismo (peça 2);</li>
 *   <li>{@code POST /api/json/shipping/quote}: peça 2 (lê um {@link ShippingOption} polimórfico) e peça 3
 *       (tipo desconhecido/ausente, propriedade desconhecida/duplicada → 400 "Invalid JSON").</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/json")
public class JsonController {

    private final ShowcaseService showcaseService;
    private final ShippingService shippingService;

    public JsonController(ShowcaseService showcaseService, ShippingService shippingService) {
        this.showcaseService = showcaseService;
        this.shippingService = shippingService;
    }

    @GetMapping("/showcase")
    public ShowcaseResponse showcase() {
        return showcaseService.showcase();
    }

    /** O tipo declarado é a interface: o Jackson escolhe o record concreto pelo {@code "type"} do corpo. */
    @PostMapping("/shipping/quote")
    public QuoteResponse quote(@RequestBody ShippingOption option) {
        return shippingService.quote(option);
    }
}
