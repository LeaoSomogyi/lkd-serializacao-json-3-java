package br.com.leaosomogyi.lkd.serializacaojson.shipping;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

/**
 * Peça 2: a regra da cotação com {@code switch} + pattern matching no sealed interface (Java 21+).
 * Se um subtipo novo entrar no {@code permits}, este {@code switch} deixa de compilar: o compilador cobra.
 * <p>
 * Equivalente .NET: {@code switch} expression por tipo ({@code ExpressShipping e => ...}).
 */
@Service
public class ShippingService {

    public QuoteResponse quote(ShippingOption option) {
        String summary = switch (option) {
            case ExpressShipping express -> "express: " + express.days() + " dia(s), frete " + formatFee(express.fee());
            case PickupShipping pickup -> "pickup: loja " + pickup.storeCode();
        };
        return new QuoteResponse(option, summary);
    }

    /** Sempre 2 casas, com ponto: 19.9 → "19.90". Fee ausente conta como 0 (igual ao decimal do .NET). */
    private static String formatFee(BigDecimal fee) {
        BigDecimal value = fee != null ? fee : BigDecimal.ZERO;
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
