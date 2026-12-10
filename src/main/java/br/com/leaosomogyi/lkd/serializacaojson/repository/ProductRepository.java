package br.com.leaosomogyi.lkd.serializacaojson.repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;

/**
 * Repository do catálogo como <b>interface do domínio</b> (mesmas operações do {@code IProductRepository}
 * do repo .NET). Id que não é ObjectId é tratado como inexistente (vazio / {@code false}), sem exceção.
 */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String id);

    Product insert(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean update(Product product);

    /** @return {@code false} se o produto não existe. */
    boolean deleteById(String id);

    /**
     * Até {@code limit} produtos em ordem de {@code _id} (asc), lidos sob demanda do cursor.
     * <p>
     * <b>Quem chama FECHA o stream</b> (try-with-resources): sem isso o cursor do Mongo vaza.
     * Equivalente .NET: {@code IAsyncEnumerable<Product> StreamAsync(int limit, CancellationToken ct)}.
     */
    Stream<Product> stream(int limit);
}
