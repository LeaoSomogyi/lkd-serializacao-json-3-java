package br.com.leaosomogyi.lkd.serializacaojson.domain;

/**
 * Disponibilidade do produto (showcase, peça 1).
 * <p>
 * No Jackson, enum sai pelo NOME da constante ({@code "LOW_STOCK"}) sem configuração nenhuma.
 * No System.Text.Json, sem o {@code JsonStringEnumConverter}, sairia como número ({@code 1}).
 */
public enum Availability {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK
}
