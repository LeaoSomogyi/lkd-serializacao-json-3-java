package br.com.leaosomogyi.lkd.serializacaojson.shipping;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * Peça 2: polimorfismo declarativo.
 * <p>
 * No JSON, o subtipo vem na propriedade {@code "type"} ({@code "express"} | {@code "pickup"}):
 * <ul>
 *   <li>na escrita, o Jackson põe o discriminador como PRIMEIRA propriedade;</li>
 *   <li>na leitura, aceita o discriminador em qualquer posição (bufferiza o que veio antes);</li>
 *   <li>tipo desconhecido ou ausente → {@code InvalidTypeIdException} → 400 {@code unknown-type}.</li>
 * </ul>
 * {@code sealed}: o compilador conhece todos os subtipos, e o {@code switch} do
 * {@link ShippingService} não precisa de {@code default}.
 * <p>
 * Equivalente .NET: {@code [JsonPolymorphic(TypeDiscriminatorPropertyName = "type")]} +
 * {@code [JsonDerivedType(typeof(ExpressShipping), "express")]} num {@code abstract record}.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ExpressShipping.class, name = "express"),
        @JsonSubTypes.Type(value = PickupShipping.class, name = "pickup")
})
public sealed interface ShippingOption permits ExpressShipping, PickupShipping {
}
