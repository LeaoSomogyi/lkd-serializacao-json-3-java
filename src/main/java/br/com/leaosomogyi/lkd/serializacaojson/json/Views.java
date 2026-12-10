package br.com.leaosomogyi.lkd.serializacaojson.json;

/**
 * Peça 4: as "views" do JSON. São só marcadores (nunca instanciados).
 * <p>
 * {@code Detail extends Summary}: quem está em {@code Summary} aparece nas duas views; quem está em
 * {@code Detail} só aparece na {@code Detail} (ou quando nenhuma view está ativa).
 * <p>
 * Equivalente .NET: {@code Json/Views.cs}, mais o atributo, o modifier do resolver e o filtro escritos à mão.
 */
public final class Views {

    private Views() {
    }

    /** Recorte enxuto: {@code id}, {@code name}, {@code price}. */
    public interface Summary {
    }

    /** Tudo do Summary + {@code sku}, {@code stock}, {@code createdAt}. */
    public interface Detail extends Summary {
    }
}
