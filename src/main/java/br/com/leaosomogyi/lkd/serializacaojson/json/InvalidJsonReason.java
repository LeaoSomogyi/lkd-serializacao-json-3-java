package br.com.leaosomogyi.lkd.serializacaojson.json;

/**
 * Peça 3: o campo {@code reason} do 400 "Invalid JSON" (valores fixos, iguais no repo .NET).
 */
public enum InvalidJsonReason {

    UNKNOWN_PROPERTY("unknown-property"),
    DUPLICATE_PROPERTY("duplicate-property"),
    UNKNOWN_TYPE("unknown-type"),
    MALFORMED("malformed");

    private final String code;

    InvalidJsonReason(String code) {
        this.code = code;
    }

    /** O texto que vai no JSON ({@code "unknown-property"}...). */
    public String code() {
        return code;
    }
}
