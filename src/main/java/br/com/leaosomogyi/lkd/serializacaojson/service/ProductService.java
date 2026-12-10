package br.com.leaosomogyi.lkd.serializacaojson.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductMapper;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductRequest;
import br.com.leaosomogyi.lkd.serializacaojson.dto.ProductResponse;
import br.com.leaosomogyi.lkd.serializacaojson.repository.ProductRepository;

/**
 * Regras de negócio do catálogo.
 */
@Service
public class ProductService {

    /** {@code limit} de summary e stream: padrão 100, sempre ajustado para [1, 1000] (fora do intervalo não dá erro). */
    public static final int DEFAULT_LIMIT = 100;
    public static final int MAX_LIMIT = 1000;

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    public static int clampLimit(Integer limit) {
        int value = limit != null ? limit : DEFAULT_LIMIT;
        return Math.max(1, Math.min(MAX_LIMIT, value));
    }

    public List<ProductResponse> findAll() {
        return repository.findAll().stream()
                .map(ProductMapper::toResponse)
                .toList();
    }

    /**
     * Peça 4: a lista que o controller serializa com a view {@code Summary}. Aqui não há nada de "view": o
     * service devolve o DTO completo e o recorte acontece no conversor HTTP.
     */
    public List<ProductResponse> summary(Integer limit) {
        try (Stream<Product> products = repository.stream(clampLimit(limit))) {
            return products.map(ProductMapper::toResponse).toList();
        }
    }

    /**
     * Peça 5: produtos em ordem de {@code _id}, um a um, direto do cursor do Mongo.
     * <p>
     * <b>Quem chama FECHA o stream</b> (try-with-resources): ele segura um cursor aberto no servidor. O
     * {@code map} não muda isso: fechar o stream derivado fecha o de origem (mesmo pipeline).
     */
    public Stream<ProductResponse> stream(Integer limit) {
        return repository.stream(clampLimit(limit)).map(ProductMapper::toResponse);
    }

    public ProductResponse findById(String id) {
        return ProductMapper.toResponse(load(id));
    }

    public ProductResponse create(ProductRequest request) {
        // O BSON date guarda milissegundos; truncamos já aqui para a resposta do POST ser igual
        // ao que um GET (Java ou .NET) vai ler depois.
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Product saved = repository.insert(ProductMapper.toNewEntity(request, now));
        log.info("Product created id={} sku={}", saved.getId(), saved.getSku());
        return ProductMapper.toResponse(saved);
    }

    public ProductResponse update(String id, ProductRequest request) {
        Product product = load(id);
        ProductMapper.copyInto(request, product);
        if (!repository.update(product)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product updated id={}", id);
        return ProductMapper.toResponse(product);
    }

    public void delete(String id) {
        if (!repository.deleteById(id)) {
            throw new ProductNotFoundException(id);
        }
        log.info("Product deleted id={}", id);
    }

    private Product load(String id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
