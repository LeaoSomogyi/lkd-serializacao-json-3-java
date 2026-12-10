package br.com.leaosomogyi.lkd.serializacaojson.json;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import br.com.leaosomogyi.lkd.serializacaojson.vendor.VendorInfo;

/**
 * Peça 4 (mix-in): anotações do Jackson para uma classe que NÃO é sua ({@link VendorInfo}).
 * <p>
 * O Jackson "cola" as anotações dos métodos daqui nos métodos de MESMA assinatura de {@code VendorInfo}:
 * <ul>
 *   <li>{@code getLegalName()} sai como {@code "name"};</li>
 *   <li>{@code getInternalCode()} some do JSON.</li>
 * </ul>
 * {@code @JacksonMixin} (Spring Boot 4; era {@code @JsonMixin} no Boot 3): o Boot acha esta classe no scan dos
 * pacotes da aplicação e registra o mix-in no {@code JsonMapper}. Zero linhas de configuração.
 * <p>
 * Equivalente .NET (à mão): {@code Json/VendorInfoContract.cs}, um modifier de {@code IJsonTypeInfoResolver}
 * que renomeia {@code LegalName} e remove {@code InternalCode} só para {@code VendorInfo}.
 */
@JacksonMixin(VendorInfo.class)
public abstract class VendorInfoMixin {

    @JsonProperty("name")
    public abstract String getLegalName();

    @JsonIgnore
    public abstract String getInternalCode();
}
