package br.com.leaosomogyi.lkd.serializacaojson.vendor;

/**
 * "Classe de terceiro": finja que esta classe veio num .jar que você não pode alterar.
 * <p>
 * Por isso ela NÃO tem nenhuma anotação do Jackson. Mesmo assim, no JSON ela sai como
 * {@code {"name": "...", "country": "BR"}} (sem {@code legalName} e sem {@code internalCode}): quem decide
 * isso é o mix-in {@link br.com.leaosomogyi.lkd.serializacaojson.json.VendorInfoMixin}.
 */
public final class VendorInfo {

    private final String legalName;
    private final String country;
    private final String internalCode;

    public VendorInfo(String legalName, String country, String internalCode) {
        this.legalName = legalName;
        this.country = country;
        this.internalCode = internalCode;
    }

    public String getLegalName() {
        return legalName;
    }

    public String getCountry() {
        return country;
    }

    /** Dado interno do fornecedor: NÃO pode sair na API. */
    public String getInternalCode() {
        return internalCode;
    }
}
