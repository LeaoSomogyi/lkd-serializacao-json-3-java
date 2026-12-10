package br.com.leaosomogyi.lkd.serializacaojson.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.bson.types.ObjectId;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;

/**
 * Fake em memória que substitui o {@code mongoProductRepository} nos testes.
 * <p>
 * Ordenado por id (ObjectId em hex cresce com o tempo, como o {@code _id} do Mongo). O {@link #stream(int)}
 * conta os streams abertos e ainda não fechados: os testes da peça 5 provam que o controller FECHA o stream
 * (o equivalente ao cursor do Mongo).
 */
public class InMemoryProductRepository implements ProductRepository {

    private final ConcurrentSkipListMap<String, Product> store = new ConcurrentSkipListMap<>();
    private final AtomicInteger openStreams = new AtomicInteger();

    @Override
    public List<Product> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<Product> findById(String id) {
        if (id == null || !ObjectId.isValid(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Product insert(Product product) {
        product.setId(new ObjectId().toHexString());
        store.put(product.getId(), product);
        return product;
    }

    @Override
    public boolean update(Product product) {
        if (product.getId() == null || !store.containsKey(product.getId())) {
            return false;
        }
        store.put(product.getId(), product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && store.remove(id) != null;
    }

    @Override
    public Stream<Product> stream(int limit) {
        openStreams.incrementAndGet();
        return new ArrayList<>(store.values()).stream()
                .limit(limit)
                .onClose(openStreams::decrementAndGet);
    }

    /** Streams abertos por {@link #stream(int)} que ninguém fechou. */
    public int openStreams() {
        return openStreams.get();
    }
}
