# lkd-serializacao-json-3-java · Serialização JSON no Spring Boot 4 (Jackson 3)

[![CI](https://github.com/LeaoSomogyi/lkd-serializacao-json-3-java/actions/workflows/ci.yml/badge.svg)](https://github.com/LeaoSomogyi/lkd-serializacao-json-3-java/actions/workflows/ci.yml)

![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 4.2](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![Jackson 3](https://img.shields.io/badge/Jackson-3-2C7BB6)
![MongoDB 8](https://img.shields.io/badge/MongoDB-8-47A248?logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)
![k6](https://img.shields.io/badge/k6-load%20test-7D64FF?logo=k6&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Este repositório é o **post #3** da série **"ASP.NET Core vs Spring Boot"** no LinkedIn. A ideia da série
**não é eleger um vencedor**: é mostrar, com código rodando, como cada stack resolve o mesmo problema e
onde cada uma brilha. Este é o lado **Java 25 + Spring Boot 4.2 (Spring MVC) + Jackson 3**. O repo irmão, com o
**mesmo contrato HTTP e o mesmo formato de dados no MongoDB**, é o
[`lkd-serializacao-json-3-net`](https://github.com/LeaoSomogyi/lkd-serializacao-json-3-net) (.NET 10 + System.Text.Json).
O índice da série e os textos dos posts ficam no [`lkd-java-vs-net-posts`](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts).

Tema deste post: **serialização JSON**. Os dois serializadores nativos chegam ao **mesmo JSON**, com filosofias
diferentes. O **Jackson 3** é um canivete suíço guiado por **anotações e módulos** (views, mix-ins, polimorfismo,
tudo declarativo), e o Spring Boot expõe boa parte disso em **propriedades** do `application.yml`. O
**System.Text.Json** é **enxuto, rápido e seguro por padrão**, e o que falta você liga em `JsonSerializerOptions`
ou escreve com *contract customization*. Do lado .NET, o MVC ainda faz **streaming de `IAsyncEnumerable<T>`** sem
uma linha a mais; aqui, esse é o pedaço feito à mão.

---

## Sumário

1. [O que este repo demonstra](#1-o-que-este-repo-demonstra)
2. [Arquitetura](#2-arquitetura)
3. [Como rodar](#3-como-rodar)
4. [Tour pelo código](#4-tour-pelo-código)
5. [A configuração inteira do serializador](#5-a-configuração-inteira-do-serializador)
6. [Pegadinhas](#6-pegadinhas)
7. [Lado a lado com o System.Text.Json](#7-lado-a-lado-com-o-systemtextjson)
8. [O que mudou no Jackson 3](#8-o-que-mudou-no-jackson-3)
9. [Testes](#9-testes)
10. [Performance (k6)](#10-performance-k6)
11. [Estrutura de pastas](#11-estrutura-de-pastas)
12. [Licença](#12-licença)

---

## 1. O que este repo demonstra

Cinco peças, cada uma com um endpoint que deixa o comportamento do serializador **visível**:

1. **Defaults e configuração global** (`GET /api/json/showcase`): um objeto fixo com acento, enum, `null`,
   `Instant`, `LocalDate`, `BigDecimal`, mapa, objeto aninhado, lista polimórfica e uma classe "de terceiro". O
   JSON é **idêntico** ao do .NET; a configuração para chegar lá é que muda (aqui, quase tudo é padrão ou YAML).
2. **Polimorfismo** (`POST /api/json/shipping/quote`): `@JsonTypeInfo` + `@JsonSubTypes` num **`sealed interface`**,
   com o discriminador `"type"` aceito **fora de ordem** no request e escrito **primeiro** na resposta.
3. **Entrada estrita**: propriedade **desconhecida**, propriedade **duplicada**, **tipo** desconhecido/ausente e JSON
   quebrado viram **400 "Invalid JSON"** com um `reason` fixo. No Spring, cada erro chega como uma **exceção com tipo**.
4. **JSON Views + mix-in** (pronto no Spring/Jackson): `GET /api/products/summary` devolve o **mesmo DTO** recortado
   com `@JsonView` (só `id`, `name`, `price`); o `supplier` do showcase é renomeado/filtrado com **`@JacksonMixin`**
   sem tocar na classe.
5. **Streaming do cursor do Mongo** (feito à mão no Spring): `GET /api/products/stream` escreve o array item a item
   com `StreamingResponseBody` + `JsonGenerator`, fechando o cursor com `try-with-resources`.

E o item fixo da série, nos dois sentidos: **o que o Spring não tem pronto** (o streaming de `IAsyncEnumerable<T>`
do .NET) está em [`ProductController#stream`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/controller/ProductController.java).
Veja a [seção 7](#o-que-o-spring-não-tem-pronto-e-tudo-bem).

Por baixo, o mesmo domínio dos posts anteriores: **MVC + Repository** (agora com `MongoTemplate`), documento no
Mongo **byte a byte compatível** com o app .NET (sem `_class`, `price` em `decimal128` com a escala, `createdAt` em
`date` UTC), **ProblemDetail (RFC 9457)** com `correlationId`, **API key** nas escritas, **Swagger** e **k6**.

---

## 2. Arquitetura

### Camadas

```mermaid
flowchart LR
    Client([Cliente HTTP])

    subgraph Web["Camada web"]
        direction TB
        F[CorrelationIdFilter<br/><i>OncePerRequestFilter</i>]
        I[ApiKeyInterceptor<br/><i>/api/products/** · POST/PUT/DELETE</i>]
        PC[ProductController<br/><i>@JsonView · StreamingResponseBody</i>]
        JC[JsonController<br/><i>showcase · quote</i>]
        ADV[GlobalExceptionHandler<br/><i>400 Invalid JSON + reason</i>]
    end

    subgraph Json["Jackson 3 (um JsonMapper para tudo)"]
        direction TB
        YML[spring.jackson.*<br/><i>application.yml</i>]
        CUS[JsonConfig<br/><i>JsonMapperBuilderCustomizer</i>]
        MIX[VendorInfoMixin<br/><i>@JacksonMixin</i>]
    end

    subgraph App["Aplicação"]
        direction TB
        PS[ProductService]
        SS[ShowcaseService]
        SH[ShippingService<br/><i>switch no sealed interface</i>]
    end

    subgraph Repo["Repository"]
        MR[MongoProductRepository<br/><i>MongoTemplate · stream()</i>]
    end

    DB[(MongoDB<br/>lkd.products)]

    Client --> F --> I --> PC
    F --> JC
    PC --> PS --> MR --> DB
    JC --> SS
    JC --> SH
    YML --> CUS --> MIX
    PC -. mesmo JsonMapper .-> CUS
```

### `GET /api/products/stream`: onde o cursor abre e onde fecha

```mermaid
sequenceDiagram
    autonumber
    participant C as Cliente
    participant T as Thread do Tomcat
    participant A as Thread async do MVC
    participant G as JsonGenerator
    participant M as MongoDB (cursor)

    C->>T: GET /api/products/stream?limit=50
    T->>T: controller devolve ResponseEntity<StreamingResponseBody><br/>(status 200 + Content-Type já definidos)
    T-->>A: MVC agenda o lambda e libera a thread do Tomcat
    A->>M: repository.stream(limit) — abre o cursor (try-with-resources)
    A->>G: writeStartArray() → "["
    loop cada lote do cursor
        M-->>A: próximos documentos
        A->>G: writePOJO(ProductResponse) → bytes na resposta
        G-->>C: pedaço do array (chunked)
    end
    A->>G: writeEndArray() → "]"
    A->>M: fim do try: stream.close() FECHA o cursor
    A-->>C: fim da resposta
```

Se o cliente cair no meio, a escrita lança `IOException`, o `try-with-resources` fecha o cursor do mesmo jeito.
Um erro **depois do primeiro byte** não vira ProblemDetail (o status 200 já foi); no .NET é igual.

### Formato no MongoDB (compartilhado com o .NET)

Banco `lkd`, coleção `products`, idêntico aos posts #1 e #2:

```js
{
  _id: ObjectId("665f1f77bcf86cd799439011"),
  name: "Teclado",
  sku: "KB-001",
  price: NumberDecimal("199.90"),      // decimal128: o expoente guarda a escala
  stock: 10,                           // int32
  createdAt: ISODate("2026-12-11T12:00:00.123Z")
}
```

Sem `_class`: o `DefaultMongoTypeMapper(null)` em [`MongoConfig`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/config/MongoConfig.java)
desliga a chave de tipo. O smoke test deixa um produto (`sku` `KB-KEEP`) gravado para o CI imprimir o documento real.

---

## 3. Como rodar

**Pré-requisito: só Docker** (com Docker Compose v2). Nada de JDK ou Maven na máquina.

```bash
git clone https://github.com/LeaoSomogyi/lkd-serializacao-json-3-java.git
cd lkd-serializacao-json-3-java
docker compose up --build
```

A API sobe em **http://localhost:8081** (o repo .NET usa a 8082, então dá para rodar os dois juntos).

**Swagger UI: http://localhost:8081/swagger** (documento OpenAPI em
[`/openapi/v1.json`](http://localhost:8081/openapi/v1.json)). Para testar uma escrita por lá:

1. Clique em **Authorize**.
2. Informe `lkd-demo-key`, confirme em **Authorize** e feche a janela.
3. Abra `POST /api/products`, clique em **Try it out** e em **Execute** (o corpo de exemplo já vem preenchido).

| Variável | Default | Para quê |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017/lkd` (no compose: `mongodb://mongo:27017/lkd`) | conexão com o Mongo |
| `APP_API_KEY` | `lkd-demo-key` | chave exigida em POST/PUT/DELETE |

### Testando todos os endpoints com `curl`

```bash
BASE=http://localhost:8081
KEY=lkd-demo-key

# Health
curl -s $BASE/health
# {"status":"UP","stack":"spring-boot-4"}

# --- Peça 1: showcase (acento cru, enum string, null omitido, datas ISO, mix-in, polimorfismo) ----
curl -s $BASE/api/json/showcase

# --- Peça 2: polimorfismo -------------------------------------------------------------------------
curl -s -X POST $BASE/api/json/shipping/quote -H 'Content-Type: application/json' \
  -d '{"type":"express","days":1,"fee":29.90}'
# {"option":{"type":"express","days":1,"fee":29.90},"summary":"express: 1 dia(s), frete 29.90"}

# discriminador FORA DE ORDEM: aceito, e na resposta ele volta primeiro
curl -s -X POST $BASE/api/json/shipping/quote -H 'Content-Type: application/json' \
  -d '{"days":2,"fee":19.9,"type":"express"}'

curl -s -X POST $BASE/api/json/shipping/quote -H 'Content-Type: application/json' \
  -d '{"type":"pickup","storeCode":"SP-01"}'
# {"option":{"type":"pickup","storeCode":"SP-01"},"summary":"pickup: loja SP-01"}

# tipo desconhecido → 400 "Invalid JSON" com reason "unknown-type" (sem "type" também)
curl -s -X POST $BASE/api/json/shipping/quote -H 'Content-Type: application/json' \
  -d '{"type":"drone","days":1}'

# --- CRUD + API key ---------------------------------------------------------------------------------
# 401: escrita sem API key
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}'

# 400 de validação (Bean Validation) com "errors" por campo
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"","sku":"","price":0,"stock":-1}'

# --- Peça 3: entrada estrita (400 "Invalid JSON" + reason) -------------------------------------------
# propriedade desconhecida → reason "unknown-property", property "color"
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10,"color":"preto"}'

# propriedade duplicada → reason "duplicate-property"
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado","name":"Mouse","sku":"KB-001","price":199.90,"stock":10}'

# JSON quebrado → reason "malformed"
curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":'

# 201 + Location (guarde o id)
ID=$(curl -s -X POST $BASE/api/products -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado","sku":"KB-001","price":199.90,"stock":10}' | jq -r .id)

# GET: "price":199.90 (a escala do BigDecimal sobrevive ao Mongo e ao JSON)
curl -s $BASE/api/products/$ID

# --- Peça 4: JSON View -------------------------------------------------------------------------------
curl -s "$BASE/api/products/summary?limit=10"
# [{"id":"...","name":"Teclado","price":199.90}]

# --- Peça 5: streaming (veja chegar em pedaços com -N) ---------------------------------------------
curl -sN "$BASE/api/products/stream?limit=1000"

# PUT e DELETE
curl -s -X PUT $BASE/api/products/$ID -H 'Content-Type: application/json' -H "X-Api-Key: $KEY" \
  -d '{"name":"Teclado mecânico","sku":"KB-001","price":249.90,"stock":5}'
curl -s -o /dev/null -w '%{http_code}\n' -X DELETE $BASE/api/products/$ID -H "X-Api-Key: $KEY"   # 204
```

O mesmo roteiro, automatizado, está em [`scripts/smoke.sh`](scripts/smoke.sh) (idêntico ao do repo .NET):

```bash
docker compose up --build -d --wait mongo app
BASE_URL=http://localhost:8081 ./scripts/smoke.sh
```

---

## 4. Tour pelo código

Base: `src/main/java/br/com/leaosomogyi/lkd/serializacaojson/`.

| Peça | Arquivo | O que faz |
|---|---|---|
| 1. Configuração global (YAML) | [`application.yml`](src/main/resources/application.yml) | `spring.jackson.*`: `non_null`, `fail-on-unknown-properties`, `default-view-inclusion`, ordem das propriedades. |
| 1, 3. Configuração global (código) | [`json/JsonConfig.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/json/JsonConfig.java) | Um `JsonMapperBuilderCustomizer` com o que não tem propriedade: `STRICT_DUPLICATE_DETECTION`. |
| 1. Showcase | [`dto/ShowcaseResponse.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/dto/ShowcaseResponse.java) + [`service/ShowcaseService.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/service/ShowcaseService.java) | Record com um pouco de tudo e os dados fixos do contrato. |
| 2. Polimorfismo | [`shipping/ShippingOption.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/shipping/ShippingOption.java) | `sealed interface` + `@JsonTypeInfo(property = "type")` + `@JsonSubTypes` (`express`, `pickup`). |
| 2. Subtipos | [`ExpressShipping`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/shipping/ExpressShipping.java), [`PickupShipping`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/shipping/PickupShipping.java) | Records que implementam o sealed interface. |
| 2. Regra | [`shipping/ShippingService.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/shipping/ShippingService.java) | `switch` com pattern matching (sem `default`: o compilador conhece os subtipos). |
| 1, 2. Endpoints | [`controller/JsonController.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/controller/JsonController.java) | `GET /api/json/showcase`, `POST /api/json/shipping/quote`. |
| 3. Entrada estrita | [`web/GlobalExceptionHandler.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/web/GlobalExceptionHandler.java) | `handleHttpMessageNotReadable` → 400 "Invalid JSON" com `reason`/`property`. |
| 3. Classificação | [`json/JsonErrorClassifier.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/json/JsonErrorClassifier.java) | Percorre a cadeia de causas: `UnrecognizedPropertyException`, `InvalidTypeIdException`, texto "Duplicate". |
| 4. Views | [`json/Views.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/json/Views.java) + [`dto/ProductResponse.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/dto/ProductResponse.java) | `Summary` / `Detail extends Summary`; `@JsonView` nos componentes do record. |
| 4. View no endpoint | [`controller/ProductController.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/controller/ProductController.java) | `@JsonView(Views.Summary.class)` no `GET /summary`. Uma anotação. |
| 4. Mix-in | [`json/VendorInfoMixin.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/json/VendorInfoMixin.java) + [`vendor/VendorInfo.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/vendor/VendorInfo.java) | `@JacksonMixin(VendorInfo.class)`: `getLegalName()` → `"name"`, `getInternalCode()` ignorado. |
| 5. Streaming (à mão) | [`controller/ProductController.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/controller/ProductController.java) | `StreamingResponseBody` + `JsonGenerator` do `JsonMapper` do Boot + `try-with-resources`. |
| 5. Cursor | [`repository/MongoProductRepository.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/repository/MongoProductRepository.java) | `MongoTemplate.stream(query.with(sort _id).limit(n))`. |
| Correlation id | [`web/CorrelationIdFilter.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/web/CorrelationIdFilter.java) | Header + MDC + atributo da requisição (o atributo sobrevive à troca de thread). |
| API key | [`web/ApiKeyInterceptor.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/web/ApiKeyInterceptor.java) + [`config/WebConfig.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/config/WebConfig.java) | `HandlerInterceptor` em `/api/products/**`, só POST/PUT/DELETE, comparação em tempo constante. |
| OpenAPI | [`config/OpenApiConfig.java`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/config/OpenApiConfig.java) | Título, versão, esquema `ApiKey`. |

---

## 5. A configuração inteira do serializador

Vale para **toda a API** (o Spring MVC e o streaming usam o MESMO bean `JsonMapper`). A coluna do .NET mostra o
que o repo irmão precisa fazer para chegar ao mesmo JSON.

| Comportamento | Aqui (Jackson 3 + Boot 4) | .NET (System.Text.Json) |
|---|---|---|
| camelCase | padrão (o nome do componente do record já é camelCase) | padrão do `JsonSerializerDefaults.Web` |
| `null` omitido | `spring.jackson.default-property-inclusion: non_null` | `DefaultIgnoreCondition = WhenWritingNull` |
| enum como string (`LOW_STOCK`) | **padrão** (nome da constante) | `JsonStringEnumConverter(JsonNamingPolicy.SnakeCaseUpper)` — sem isso sai `1` |
| acentos sem escape (`mecânico`) | **padrão** (UTF-8 cru) | `JavaScriptEncoder.Create(UnicodeRanges.All)` — o padrão escapa tudo fora do ASCII |
| datas ISO-8601 | **padrão do Jackson 3** (`Instant` → `...Z`, `LocalDate` → `2026-12-11`; java.time embutido, sem módulo) | padrão (`DateTime` UTC → `...Z`, `DateOnly` nativo) |
| `BigDecimal` com a escala (`199.90`) | **padrão** | padrão (`decimal` guarda a escala) |
| propriedade desconhecida → erro | `spring.jackson.deserialization.fail-on-unknown-properties: true` (desligado por padrão no Jackson 3, igual ao STJ) | `UnmappedMemberHandling = Disallow` |
| propriedade duplicada → erro | `StreamReadFeature.STRICT_DUPLICATE_DETECTION` no `JsonMapperBuilderCustomizer` | `AllowDuplicateProperties = false` (novo no .NET 10) |
| discriminador fora de ordem | **padrão** (o Jackson bufferiza) | `AllowOutOfOrderMetadataProperties = true` |
| mix-in | `@JacksonMixin` (o Boot acha no scan) | modifier de `IJsonTypeInfoResolver` (à mão) |
| views | `@JsonView` + `spring.jackson.mapper.default-view-inclusion: false` | atributo + modifier + filtro (à mão) |

O YAML ([`application.yml`](src/main/resources/application.yml)):

```yaml
spring:
  jackson:
    default-property-inclusion: non_null            # null some do JSON
    deserialization:
      fail-on-unknown-properties: true              # desligado por padrão no Jackson 3; a API estrita liga
    mapper:
      default-view-inclusion: false                 # sem @JsonView = fora de qualquer view
      sort-properties-alphabetically: false         # ordem de declaração (igual ao STJ)
```

E o único pedaço em Java ([`JsonConfig`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/json/JsonConfig.java)):

```java
@Bean
public JsonMapperBuilderCustomizer lkdJsonMapperCustomizer() {
    return new JsonMapperBuilderCustomizer() {
        @Override
        public void customize(JsonMapper.Builder builder) {
            // feature do PARSER: {"name":"a","name":"b"} vira erro em vez de "o último vence"
            builder.enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION);
        }
    };
}
```

O mix-in não precisa de linha nenhuma aqui: o Boot 4 encontra a classe anotada com `@JacksonMixin` no scan dos
pacotes da aplicação. Resumo para o post: **no Spring, metade da configuração é YAML e a outra metade é padrão.**

---

## 6. Pegadinhas

1. **O Jackson 3 mudou de pacote.** Core e databind agora são `tools.jackson.core` / `tools.jackson.databind`
   (`JsonMapper`, `JsonGenerator`, `UnrecognizedPropertyException`...). As **anotações continuam** em
   `com.fasterxml.jackson.annotation` (`@JsonView`, `@JsonTypeInfo`, `@JsonProperty`). Se alguma biblioteca ainda
   trouxer o Jackson 2 (`com.fasterxml.jackson.databind`), um import errado **compila e não faz nada**: o Spring MVC
   usa o `JsonMapper` do Jackson 3. Confira com `mvn dependency:tree -Dincludes=com.fasterxml.jackson.core`.
2. **No Jackson 3, `FAIL_ON_UNKNOWN_PROPERTIES` vem desligado por padrão** (no Jackson 2 vinha ligado, e era o
   Spring Boot quem desligava). Quem migra achando que "o Jackson é estrito e o Boot afrouxa" erra a premissa: agora
   o Jackson 3 puro aceita campo desconhecido, igual ao System.Text.Json. Uma API estrita precisa ligar no YAML. O
   [`JacksonDefaultsTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/json/JacksonDefaultsTest.java)
   prova o padrão (o CI derrubou a primeira versão deste teste, que esperava a exceção).
3. **`@JsonView` + `default-view-inclusion`.** Com `true`, uma propriedade **sem** `@JsonView` entra em **toda** view:
   um campo novo esquecido sem anotação vaza no `/summary`. Deixe `false` explícito.
4. **`@WebMvcTest` e a configuração do Jackson.** O slice inclui a auto-configuração do Jackson (e lê o
   `application.yml`), mas uma `@Configuration` sua, como o `JsonConfig`, **só entra com `@Import`**.
5. **`MongoTemplate.stream(...)` segura um cursor aberto.** Sempre `try-with-resources`. E por que não devolver
   `Stream<ProductResponse>` direto do controller? O Jackson até serializa, mas **ninguém fecha o stream**, e o cursor
   fica aberto no servidor até expirar.
6. **`StreamingResponseBody` roda em outra thread** (executor async do MVC): o MDC não vai junto (os logs de dentro
   do lambda saem sem correlation id; o header `X-Correlation-Id` já foi), e um erro depois do primeiro byte **não
   vira ProblemDetail**. E cuidado com o `close()`: fechar o `JsonGenerator` fecharia o stream da resposta, que é do
   MVC; aqui ele recebe uma casca que transforma `close()` em `flush()`.
7. **Propriedade duplicada não tem exceção própria.** Quem detecta é o parser, com um `StreamReadException` genérico:
   a classificação depende do **texto** ("Duplicate ..."), e o `property` sai por regex (melhor esforço).
   Desconhecida e tipo inválido, ao contrário, têm classe própria (`UnrecognizedPropertyException`,
   `InvalidTypeIdException`).
8. **Escala do `BigDecimal`.** `199.90` sai `199.90`. Cuidado com `stripTrailingZeros()` (vira `199.9`) e com
   `new BigDecimal(199.90)` (double: vira `199.900000000000005684...`). Use sempre o construtor de `String`.
9. **Lições dos posts anteriores**: `@ApiResponse` 201/204 (o springdoc não enxerga o `ResponseEntity` em runtime);
   `@MockBean` não existe mais (use `@MockitoBean`); springdoc 3.2.1 fixo no `pom.xml` (fora do BOM do Boot).
10. **Subtipo com propriedade chamada `type`.** Conflita com o discriminador. No Jackson, a saída é
    `include = JsonTypeInfo.As.EXISTING_PROPERTY` (o próprio campo vira o discriminador). No .NET 10, o mesmo
    conflito lança `InvalidOperationException` no primeiro uso (validação nova de nomes de metadados).
11. **`{"NAME":"x"}`**: aqui é propriedade desconhecida (400). No .NET, o `JsonSerializerDefaults.Web` é
    *case-insensitive* e aceita. Diferença real, mantida de propósito.
12. **Teste com acento e MockMvc.** `application/json` sai sem `charset`, e o `MockHttpServletResponse` decodifica
    em ISO-8859-1 por padrão: o "mecânico" vira lixo **só no teste**. Use `getContentAsString(StandardCharsets.UTF_8)`.
13. **O Swagger mente sobre o mix-in.** A resposta real do `/api/json/showcase` traz `supplier: {"name", "country"}`,
    mas o schema `VendorInfo` no `/swagger` mostra `legalName`, `country` e `internalCode`: o springdoc monta o
    schema pela classe e não aplica o `@JacksonMixin`. Ou seja, a documentação anuncia um campo que a API nunca
    devolve (e um campo interno que ela esconde de propósito). No .NET, o `Microsoft.AspNetCore.OpenApi` gera o
    schema a partir do mesmo contrato do System.Text.Json (já com o modifier), e o `VendorInfo` aparece só com
    `name` e `country`. Para corrigir aqui, os caminhos são um `ModelConverter` do springdoc ou um
    `@Schema(implementation = ...)` no campo `supplier` apontando para um DTO só de documentação (não testados neste repo).

---

## 7. Lado a lado com o System.Text.Json

| Conceito | Jackson 3 / Spring Boot 4 (este repo) | System.Text.Json / ASP.NET Core 10 (repo irmão) |
|---|---|---|
| Objeto central | `JsonMapper` (imutável, via builder) | `JsonSerializerOptions` (congelado no primeiro uso) |
| Configuração no framework | `spring.jackson.*` + `JsonMapperBuilderCustomizer` | `AddControllers().AddJsonOptions(...)` |
| Renomear propriedade | `@JsonProperty("name")` | `[JsonPropertyName("name")]` |
| Ignorar propriedade | `@JsonIgnore` | `[JsonIgnore]` |
| Omitir `null` | `@JsonInclude(NON_NULL)` / `default-property-inclusion` | `JsonIgnoreCondition.WhenWritingNull` |
| Polimorfismo | `@JsonTypeInfo` + `@JsonSubTypes` | `[JsonPolymorphic]` + `[JsonDerivedType]` |
| Conversor customizado | `ValueSerializer` / `ValueDeserializer` (ex-`JsonSerializer`/`JsonDeserializer` no Jackson 2) | `JsonConverter<T>` |
| Registrar conversor | `@JacksonComponent` (Boot 4; ex-`@JsonComponent`) | `Converters.Add(...)` |
| Anotar classe de terceiro | **`@JacksonMixin`** | modifier de `IJsonTypeInfoResolver` (à mão) |
| Recortes por endpoint | **`@JsonView`** | à mão (atributo + modifier + filtro) |
| Array em streaming | `StreamingResponseBody` + `JsonGenerator` (à mão) | **`IAsyncEnumerable<T>`** |
| Propriedade desconhecida | `FAIL_ON_UNKNOWN_PROPERTIES` | `UnmappedMemberHandling.Disallow` |
| Propriedade duplicada | `STRICT_DUPLICATE_DETECTION` | `AllowDuplicateProperties = false` |
| Erro de leitura chega como | exceção **com tipo** (`UnrecognizedPropertyException`...) | **texto** no `ModelState` |
| Geração em tempo de compilação | não há equivalente (Blackbird/Afterburner aceleram a reflexão, é outra coisa) | source generator (`JsonSerializerContext`) |

### O que o Spring não tem pronto (e tudo bem)

No ASP.NET Core, uma action que devolve **`IAsyncEnumerable<ProductResponse>`** já sai como um array JSON escrito
**item a item**: o `SystemTextJsonOutputFormatter` não bufferiza a lista, e o `await foreach` descarta o cursor do
Mongo no fim (ou quando o cliente cai, via `CancellationToken`). Zero código de infraestrutura.

No Spring MVC não existe esse atalho para JSON array. Dá para fazer, e o código cabe numa tela
([`ProductController#stream`](src/main/java/br/com/leaosomogyi/lkd/serializacaojson/controller/ProductController.java)):

```java
StreamingResponseBody body = out -> {
    try (Stream<ProductResponse> products = service.stream(limit);             // segura o cursor do Mongo
         JsonGenerator generator = jsonMapper.createGenerator(new NonClosingOutputStream(out))) {
        generator.writeStartArray();
        products.forEach(generator::writePOJO);   // cada item com a configuração global do Boot
        generator.writeEndArray();
    }                                             // fecha o cursor, aconteça o que acontecer
};
return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
```

O comportamento observável é o mesmo nos dois repos (`GET /api/products/stream?limit=N`, mesmo corpo do
`GET /api/products`), e o teste [`JsonApiTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/JsonApiTest.java)
prova que o stream é fechado (o repository em memória conta os streams abertos). Bônus do lado Spring: como o
`JsonGenerator` vem do mesmo `JsonMapper`, o streaming herda `non_null`, mix-ins e afins sem configuração extra.

> No repo .NET, a seção **"O que o .NET não tem pronto (e tudo bem)"** mostra o outro sentido: **JSON Views** e
> **mix-in**, que aqui são uma anotação cada, escritos à mão com *contract customization*.

---

## 8. O que mudou no Jackson 3

Resumo do que aparece neste repo (detalhes no [guia de migração](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md)
e no [anúncio do Spring](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring/)):

- **Pacote novo**: `tools.jackson.*` para core e databind; anotações continuam em `com.fasterxml.jackson.annotation`.
- **`JsonMapper` imutável**: tudo via `JsonMapper.builder()...build()`; nada de `mapper.configure(...)` depois.
- **Exceções unchecked**: a raiz é `JacksonException` (`RuntimeException`). Acabou o `throws JsonProcessingException`.
- **java.time embutido**: sem `jackson-datatype-jsr310`; datas em **ISO-8601 por padrão** (`WRITE_DATES_AS_TIMESTAMPS` desligado).
- **Padrões novos**: vários defaults mudaram em relação ao Jackson 2 (datas, views, ordem de propriedades...); este
  repo fixa no YAML os que importam para o contrato, para não depender do padrão da versão.
- **No Spring Boot 4**: `JsonMapperBuilderCustomizer` (em `org.springframework.boot.jackson.autoconfigure`),
  `@JacksonComponent` e `@JacksonMixin` (eram `@JsonComponent`/`@JsonMixin`), e o conversor HTTP do Spring MVC
  passou a ser o `JacksonJsonHttpMessageConverter`.

---

## 9. Testes

Nenhum teste depende de Mongo no ar. O job `docker-smoke` do CI cobre o Mongo de verdade.

| Teste | Tipo | Cobre |
|---|---|---|
| [`JsonApiTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/JsonApiTest.java) | `@SpringBootTest` + MockMvc | showcase igual ao contrato (árvore JSON + trechos crus), quote (express, pickup, fora de ordem, tipo desconhecido/ausente), entrada estrita (unknown/duplicate/malformed com `reason`, também no PUT), validação continua sendo validação, escala `199.90`, summary com 3 chaves, stream (`asyncDispatch`, `limit`, ordem e **stream fechado**) |
| [`BootJsonMapperTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/json/BootJsonMapperTest.java) | `@SpringBootTest` (sem HTTP) | o `JsonMapper` do Boot: mix-in detectado, `null` omitido, desconhecida e duplicada recusadas, escala do decimal na leitura |
| [`JacksonDefaultsTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/json/JacksonDefaultsTest.java) | unitário | padrões do Jackson 3 puro: `Instant`/`LocalDate` ISO, enum pelo nome, acento cru, escala do `BigDecimal`, desconhecida e duplicada passam caladas |
| [`JsonErrorClassifierTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/json/JsonErrorClassifierTest.java) | unitário | classificação com exceções **reais** do Jackson 3 (geradas no teste), inclusive embrulhadas pelo Spring |
| [`ProductControllerTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/controller/ProductControllerTest.java) | `@WebMvcTest` + `@MockitoBean` | contrato do CRUD, `@JsonView` no slice, 401/400/404/500 ProblemDetail, correlation id inseguro → UUID |
| [`OpenApiTest`](src/test/java/br/com/leaosomogyi/lkd/serializacaojson/config/OpenApiTest.java) | `@SpringBootTest` | documento, esquema `ApiKey` só nas escritas, 201/204, `/stream` documentado como array, redirect do `/swagger` |

Nos testes `@SpringBootTest`, o bean `mongoProductRepository` é trocado por um fake em memória com **`@TestBean`**
(Spring Framework 6.2+), que também implementa o `stream(limit)`.

Com JDK 25 e Maven 3.9 instalados:

```bash
mvn verify
```

Ou só com Docker, sem instalar nada:

```bash
docker run --rm -v "$PWD":/workspace -w /workspace maven:3.9-eclipse-temurin-25 mvn -B verify
```

> O build da imagem (`Dockerfile`) usa `-DskipTests` de propósito: a imagem não depende de nada além do código.

---

## 10. Performance (k6)

O script [`perf/load.js`](perf/load.js) é **idêntico** nos dois repos (só muda o ambiente, via env). O objetivo é
medir o **custo da serialização e da desserialização** por requisição:

1. **setup**: espera o `/health` (e lê o `stack`) e cria **50 produtos** (com API key);
2. **cenário** `constant-vus`: **50 VUs por 30s**; cada iteração faz:
   - `GET /api/products/{id}`: objeto simples (com Mongo);
   - `GET /api/json/showcase`: objeto rico sem banco (enum, datas, mapa, polimorfismo, mix-in);
   - `POST /api/json/shipping/quote`: **desserialização polimórfica** (metade com o discriminador fora de ordem,
     que obriga o Jackson a bufferizar);
   - `GET /api/products/stream?limit=50`: **array escrito em streaming** (50 produtos);
3. **thresholds**: p95 < 250 ms (produto, showcase, quote), p95 < 500 ms (stream) e erro < 1%;
4. **summary** com `avg`, `p(50)`, `p(95)`, `p(99)` no stdout e em `perf/results/summary-spring-boot-4.json`.

```bash
# 1) suba o app com o banco zerado (o setup cria os 50 produtos que o stream?limit=50 devolve)
docker compose down -v && docker compose up --build -d

# 2) rodada "fria" (JVM recém-iniciada, JIT ainda aquecendo)
docker compose --profile perf run --rm k6

# 3) rodada "quente" (mesmo container, logo em seguida; o stream continua limitado a 50 itens)
docker compose --profile perf run --rm k6
```

**Como interpretar:**

- NÃO é benchmark definitivo de Java vs .NET. Compare **p95/p99** (cauda), não só a média.
- O showcase e o quote isolam o serializador (sem I/O); o produto e o stream somam o Mongo.
- A **primeira rodada** inclui o aquecimento do JIT (o Jackson também gera e cacheia serializadores no primeiro uso
  de cada tipo). Compare fria com fria e quente com quente.
- Rode **na mesma máquina**, um app por vez, com os **mesmos limites** (`cpus: "2"`, `mem_limit: 1g`).

### Resultados

Medido em 10/12/2026 num Apple M5 (10 núcleos, 16 GB), macOS 27.2.1, Docker 29.9.3 (VM com ~8 GB), Java 25 / Spring Boot 4.2.0, MongoDB 8.3.17, k6 2.4.0, notebook na tomada.

**Rodada fria e rodada quente** (uma medição de cada, no mesmo container, banco zerado antes da fria; latências em ms; `req/s` é por endpoint):

| Cenário | Endpoint | avg | p50 | p95 | p99 | req/s |
|---|---|---|---|---|---|---|
| Frio | `GET /api/products/{id}` | 12,08 | 2,72 | 76,14 | 86,88 | 965 |
| Frio | `GET /api/json/showcase` | 7,38 | 1,49 | 70,61 | 81,05 | 965 |
| Frio | `POST /api/json/shipping/quote` | 6,79 | 1,50 | 69,45 | 81,22 | 965 |
| Frio | `GET /api/products/stream` | 23,38 | 6,11 | 91,14 | 181,54 | 965 |
| Quente | `GET /api/products/{id}` | 3,74 | 1,18 | 6,44 | 63,25 | 3.260 |
| Quente | `GET /api/json/showcase` | 2,35 | 0,69 | 2,96 | 59,41 | 3.260 |
| Quente | `POST /api/json/shipping/quote` | 2,20 | 0,68 | 2,76 | 58,15 | 3.260 |
| Quente | `GET /api/products/stream` | 6,85 | 2,97 | 55,74 | 66,00 | 3.260 |

**Número usado no [artigo da série](https://github.com/LeaoSomogyi/lkd-java-vs-net-posts/tree/main/posts/03-serializacao-json)** (carga inteira, os 4 endpoints juntos): mediana de 4 rodadas, cada uma em container novo, depois de 1 de warmup descartada.

| req/s | p50 | p95 | p99 | req/s (mín–máx) | p99 (mín–máx) |
|---|---|---|---|---|---|
| 3.478 | 2,87 ms | 79,72 ms | 99,15 ms | 3.346–3.933 | 94,73–99,79 ms |

> Como cada rodada da mediana começa com a JVM recém-iniciada, ela fica perto da rodada **fria**. Com o container já aquecido, o throughput desta medição foi cerca de 3,4 vezes maior.

---

## 11. Estrutura de pastas

```text
lkd-serializacao-json-3-java/
├── .github/workflows/ci.yml        # build + testes, depois compose + smoke test
├── Dockerfile                      # multi-stage: maven:3.9-eclipse-temurin-25 → eclipse-temurin:25-jre
├── docker-compose.yml              # mongo:8 + app (8081) + k6 (profile "perf")
├── pom.xml                         # Spring Boot 4.2.0 (Jackson 3 gerenciado), Java 25, springdoc 3.2.1
├── perf/
│   ├── load.js                     # script k6 (idêntico ao do repo .NET)
│   └── results/                    # summaries gerados pelo k6
├── scripts/
│   └── smoke.sh                    # smoke test do contrato HTTP (idêntico ao do repo .NET)
└── src/
    ├── main/
    │   ├── java/br/com/leaosomogyi/lkd/serializacaojson/
    │   │   ├── LkdSerializacaoJsonApplication.java
    │   │   ├── config/             # MongoConfig (sem _class), OpenApiConfig, WebConfig
    │   │   ├── controller/         # ProductController (view + streaming), JsonController, HealthController
    │   │   ├── domain/             # Product (@Document "products"), Availability
    │   │   ├── dto/                # ProductRequest/Response (views), ShowcaseResponse, Dimensions, HealthResponse
    │   │   ├── json/               # JsonConfig (customizer), Views, VendorInfoMixin (@JacksonMixin),
    │   │   │                       # JsonErrorClassifier, InvalidJsonReason
    │   │   ├── repository/         # ProductRepository (domínio), MongoProductRepository (MongoTemplate)
    │   │   ├── service/            # ProductService, ShowcaseService
    │   │   ├── shipping/           # ShippingOption (sealed + @JsonTypeInfo), Express/Pickup, ShippingService
    │   │   ├── vendor/             # VendorInfo ("classe de terceiro", sem anotações)
    │   │   └── web/                # CorrelationIdFilter, ApiKeyInterceptor, GlobalExceptionHandler
    │   └── resources/
    │       └── application.yml     # spring.jackson.* (metade da configuração do serializador)
    └── test/java/br/com/leaosomogyi/lkd/serializacaojson/
        ├── AbstractApplicationTest.java       # @SpringBootTest + @TestBean (fake em memória)
        ├── JsonApiTest.java
        ├── config/OpenApiTest.java
        ├── controller/ProductControllerTest.java
        ├── json/                               # JacksonDefaultsTest, BootJsonMapperTest, JsonErrorClassifierTest
        └── repository/InMemoryProductRepository.java
```

---

## 12. Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](LICENSE).

Feito por **Leão Somogyi** ([@LeaoSomogyi](https://github.com/LeaoSomogyi)) como parte da série *ASP.NET Core vs Spring Boot*.
