package br.com.leaosomogyi.lkd.serializacaojson;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.leaosomogyi.lkd.serializacaojson.repository.InMemoryProductRepository;
import br.com.leaosomogyi.lkd.serializacaojson.repository.ProductRepository;

/**
 * Base dos testes com o contexto INTEIRO ({@code @SpringBootTest}): o {@code JsonMapper} do Boot com o
 * {@code application.yml}, o {@code JsonConfig}, o {@code @JacksonMixin} achado no scan e o springdoc.
 * <p>
 * Sem Mongo no ar: o bean {@code mongoProductRepository} é trocado por um fake em memória com
 * {@code @TestBean} (Spring Framework 6.2+). O driver do Mongo é criado, mas conecta de forma preguiçosa e
 * nunca é usado. Todas as subclasses compartilham a mesma configuração, então o Spring reaproveita UM contexto.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractApplicationTest {

    @TestBean(name = "mongoProductRepository", methodName = "inMemoryProductRepository")
    protected ProductRepository mongoProductRepository;

    @Autowired
    protected MockMvc mvc;

    static ProductRepository inMemoryProductRepository() {
        return new InMemoryProductRepository();
    }

    protected InMemoryProductRepository repository() {
        return (InMemoryProductRepository) mongoProductRepository;
    }
}
