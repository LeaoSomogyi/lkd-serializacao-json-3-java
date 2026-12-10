package br.com.leaosomogyi.lkd.serializacaojson.shipping;

/**
 * Resposta do {@code POST /api/json/shipping/quote}.
 * <p>
 * {@code option} é declarado com o tipo BASE ({@link ShippingOption}): é isso que faz o Jackson escrever o
 * discriminador {@code "type"} de volta. Com o tipo concreto ({@code ExpressShipping}) o {@code @JsonTypeInfo}
 * continuaria valendo (ele é herdado da interface), mas no .NET não: lá o discriminador só sai quando o tipo
 * declarado é a base. Declarar a base nos dois lados deixa a regra igual.
 */
public record QuoteResponse(ShippingOption option, String summary) {
}
