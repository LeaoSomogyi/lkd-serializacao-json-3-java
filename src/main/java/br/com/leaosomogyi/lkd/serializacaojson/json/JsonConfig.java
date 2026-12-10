package br.com.leaosomogyi.lkd.serializacaojson.json;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * O que a configuração global do Jackson precisa e NÃO tem propriedade no {@code application.yml}.
 * <p>
 * O resto (null omitido, falhar em propriedade desconhecida, views, ordem) está em {@code spring.jackson.*}.
 * O Boot aplica primeiro as propriedades e depois TODOS os {@link JsonMapperBuilderCustomizer} sobre o MESMO
 * {@code JsonMapper.Builder}: o {@code JsonMapper} resultante é um bean único, usado pelo conversor HTTP do
 * Spring MVC e injetável em qualquer lugar (a peça 5 o usa para escrever o array em streaming).
 * <p>
 * No Jackson 3 o {@code JsonMapper} é IMUTÁVEL: toda configuração passa pelo builder (não existe mais
 * {@code mapper.configure(...)} depois de pronto).
 * <p>
 * Equivalente .NET: {@code Configuration/JsonConfiguration.cs} ({@code AddJsonOptions}).
 */
@Configuration(proxyBeanMethods = false)
public class JsonConfig {

    @Bean
    public JsonMapperBuilderCustomizer lkdJsonMapperCustomizer() {
        return new JsonMapperBuilderCustomizer() {
            @Override
            public void customize(JsonMapper.Builder builder) {
                // Peça 3: {"name":"a","name":"b"} vira erro em vez de "o último vence".
                // É feature do PARSER (StreamReadFeature), não do databind: detecta no nível dos tokens.
                // .NET 10: AllowDuplicateProperties = false.
                builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION);

                // Mix-in (peça 4): NÃO precisa de linha aqui. O Boot 4 acha o @JacksonMixin no scan
                // (json/VendorInfoMixin.java) e registra sozinho. Plano B, se um dia não detectar:
                //   builder.addMixIn(VendorInfo.class, VendorInfoMixin.class);
            }
        };
    }
}
