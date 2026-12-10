package br.com.leaosomogyi.lkd.serializacaojson.repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import br.com.leaosomogyi.lkd.serializacaojson.domain.Product;

/**
 * O repository "de verdade", com {@link MongoTemplate} (e não Spring Data Repository): a peça 5 precisa do
 * {@code MongoTemplate.stream(...)} com {@code limit} e ordenação.
 * <p>
 * Nome explícito ({@code "mongoProductRepository"}): é por ele que os testes trocam este bean por um fake
 * em memória ({@code @TestBean}).
 */
@Repository("mongoProductRepository")
public class MongoProductRepository implements ProductRepository {

    private static final Sort BY_ID = Sort.by(Sort.Direction.ASC, "_id");

    private final MongoTemplate mongo;

    public MongoProductRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public List<Product> findAll() {
        return mongo.find(new Query().with(BY_ID), Product.class);
    }

    @Override
    public Optional<Product> findById(String id) {
        if (!isValid(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(mongo.findById(id, Product.class));
    }

    @Override
    public Product insert(Product product) {
        return mongo.insert(product);
    }

    @Override
    public boolean update(Product product) {
        if (!isValid(product.getId()) || !mongo.exists(byId(product.getId()), Product.class)) {
            return false;
        }
        mongo.save(product);
        return true;
    }

    @Override
    public boolean deleteById(String id) {
        if (!isValid(id)) {
            return false;
        }
        return mongo.remove(byId(id), Product.class).getDeletedCount() > 0;
    }

    /**
     * Peça 5: {@code MongoTemplate.stream} devolve um {@link Stream} "preguiçoso" que segura um CURSOR aberto
     * no servidor. Os documentos chegam em lotes, conforme o stream é consumido; nada de lista inteira na memória.
     * Quem chama é responsável por fechar (try-with-resources).
     */
    @Override
    public Stream<Product> stream(int limit) {
        return mongo.stream(new Query().with(BY_ID).limit(limit), Product.class);
    }

    private static boolean isValid(String id) {
        return id != null && ObjectId.isValid(id);
    }

    /** O mapeador converte o String (24 hex) para ObjectId porque o campo é o {@code @Id}. */
    private static Query byId(String id) {
        return new Query(Criteria.where("id").is(id));
    }
}
