package com.bookworm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fluxo completo da loja sobre PostgreSQL real: login, catálogo, carrinho, checkout, pagamento e cancelamento. */
@SpringBootTest(properties = "bookworm.jwt.secret=segredo-somente-para-testes-0123456789-abcdef")
@AutoConfigureMockMvc
@Testcontainers
class BookwormApiTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    static final String SPRING_BOOT = "40000000-0000-0000-0000-000000000006"; // ebook, 79.00
    static final String HEARTS = "40000000-0000-0000-0000-000000000007";      // ebook, 24.90
    static final String MINIMALISM = "40000000-0000-0000-0000-000000000001";  // paperback, 49.90
    static final String ORBIT = "40000000-0000-0000-0000-000000000004";       // paperback, 54.90
    static final String OUT_OF_STOCK = "40000000-0000-0000-0000-000000000012";
    static final String MEMBER_ID = "50000000-0000-0000-0000-000000000001";
    static final String PAST_ORDER = "60000000-0000-0000-0000-000000000001";
    static final String ADDRESS = "70000000-0000-0000-0000-000000000001";
    static final String TEST_EMAIL = "teste@example.com";
    static final String TEST_PASSWORD = "Teste@12345";

    static final String CARD_OK = "{\"method\":\"CREDIT_CARD\",\"cardNumber\":\"4111111111111111\","
            + "\"nameOnCard\":\"Maria Silva\",\"cvv\":\"123\",\"expiry\":\"12/2099\"}";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwordEncoder;

    String token;

    /**
     * O seed (V2) traz só catálogo e cupons. A cada teste recriamos um membro, um endereço e um pedido
     * entregue (histórico para recomendações e "Buy It Again"), apenas dentro do banco de teste.
     */
    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from cart_item");
        jdbc.update("delete from payment");
        jdbc.update("delete from order_item");
        jdbc.update("delete from orders");
        jdbc.update("delete from address");
        jdbc.update("delete from member");
        jdbc.update("delete from revoked_token");
        jdbc.update("update product set stock_quantity = 40 where id = ?::uuid", MINIMALISM);
        jdbc.update("update product set stock_quantity = 30 where id = ?::uuid", ORBIT);

        jdbc.update("insert into member (id, name, email, password_hash, role, entitlements, gift_points) "
                + "values (?::uuid, 'Maria Silva', ?, ?, 'REGISTERED_USER', 'catalog:books', 500)",
                MEMBER_ID, TEST_EMAIL, passwordEncoder.encode(TEST_PASSWORD));
        jdbc.update("insert into address (id, member_id, first_name, last_name, email, line1, line2, city, state, "
                + "postal_code, country, phone, default_address, saved, created_at) values (?::uuid, ?::uuid, 'Maria', "
                + "'Silva', ?, 'Rua das Flores, 100', 'Apto 21', 'São Paulo', 'SP', '01000-000', 'BR', "
                + "'+5511999990000', true, true, now() - interval '30 days')", ADDRESS, MEMBER_ID, TEST_EMAIL);
        jdbc.update("insert into orders (id, member_id, status, items_total, tax, delivery_charges, coupon_code, "
                + "coupon_discount, gift_points_redeemed, gift_points_discount, grand_total, shipping_address_id, "
                + "created_at, cancellable_until, estimated_delivery_date) values (?::uuid, ?::uuid, 'DELIVERED', "
                + "104.80, 5.24, 0.00, null, 0.00, 0, 0.00, 110.04, ?::uuid, now() - interval '10 days', "
                + "now() - interval '8 days', (now() - interval '5 days')::date)", PAST_ORDER, MEMBER_ID, ADDRESS);
        jdbc.update("insert into order_item (id, order_id, product_id, quantity, unit_price, subtotal, "
                + "estimated_delivery_date) values (?::uuid, ?::uuid, ?::uuid, 1, 49.90, 49.90, now()::date), "
                + "(?::uuid, ?::uuid, ?::uuid, 1, 54.90, 54.90, now()::date)",
                "61000000-0000-0000-0000-000000000001", PAST_ORDER, MINIMALISM,
                "61000000-0000-0000-0000-000000000002", PAST_ORDER, ORBIT);
        token = login(TEST_EMAIL, TEST_PASSWORD);
    }

    // ------------------------------------------------------------ helpers
    String login(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return body(r).get("accessToken").asText();
    }

    JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsString());
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token);
    }

    MockHttpServletRequestBuilder postJson(String url, String content) {
        return auth(post(url)).contentType(MediaType.APPLICATION_JSON).content(content);
    }

    MockHttpServletRequestBuilder patchJson(String url, String content) {
        return auth(patch(url)).contentType(MediaType.APPLICATION_JSON).content(content);
    }

    void addToCart(String productId, int qty) throws Exception {
        mvc.perform(postJson("/cart/items", "{\"productId\":\"" + productId + "\",\"quantity\":" + qty + "}"))
                .andExpect(status().isCreated());
    }

    JsonNode createOrder(String extra) throws Exception {
        MvcResult r = mvc.perform(postJson("/orders", "{\"shippingAddressId\":\"" + ADDRESS + "\"" + extra + "}"))
                .andExpect(status().isCreated()).andReturn();
        return body(r);
    }

    JsonNode pay(String orderId, String key, String payload, int expectedStatus) throws Exception {
        MvcResult r = mvc.perform(auth(post("/orders/" + orderId + "/payments"))
                        .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().is(expectedStatus)).andReturn();
        return body(r);
    }

    // ----------------------------------------------------------------- UI
    @Test
    void webUiIsServedPubliclyAndApiStaysProtected() throws Exception {
        // MockMvc não segue forwards: "/" deve encaminhar para o index.html, que é servido publicamente
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl("/index.html"));
        String html = mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Book Worm")))
                .andReturn().getResponse().getContentAsString();
        // os assets do React têm hash no nome: o teste os descobre pelo próprio index.html
        java.util.regex.Matcher assets = java.util.regex.Pattern.compile("/api/v1(/assets/[^\"]+)").matcher(html);
        int found = 0;
        while (assets.find()) {
            mvc.perform(get(assets.group(1))).andExpect(status().isOk());
            found++;
        }
        assertThat(found).as("index.html deve referenciar os assets compilados do React").isGreaterThanOrEqualTo(2);
        mvc.perform(get("/orders")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerUiServesTheOpenApiContractPublicly() throws Exception {
        mvc.perform(get("/openapi.yaml")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("openapi: 3.0.3")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/orders/{orderId}/payments")));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        // a UI busca a configuração aqui; sem acesso público a página abriria em branco.
        // O MockMvc não aplica o context-path, então o url esperado é só "/openapi.yaml";
        // em execução real ele vira /api/v1/openapi.yaml (conferido por curl).
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("/openapi.yaml"));
    }

    // --------------------------------------------------------------- Auth
    @Test
    void loginWithWrongPasswordReturnsProblem401() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + TEST_EMAIL + "\",\"password\":\"errada\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void registerCreatesUserThatCanLogIn() throws Exception {
        String payload = "{\"name\":\"João Souza\",\"email\":\"joao@example.com\",\"password\":\"Senha@1234\"}";
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("joao@example.com"))
                .andExpect(jsonPath("$.role").value("REGISTERED_USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
        assertThat(login("joao@example.com", "Senha@1234")).isNotBlank();

        // e-mail repetido (sem diferenciar maiúsculas) => 409
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Outro\",\"email\":\"JOAO@example.com\",\"password\":\"Senha@1234\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void registerValidatesInput() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"email\":\"invalido\",\"password\":\"curta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401Problem() throws Exception {
        mvc.perform(get("/cart")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void logoutRevokesToken() throws Exception {
        mvc.perform(auth(post("/auth/logout"))).andExpect(status().isNoContent());
        mvc.perform(auth(get("/members/me"))).andExpect(status().isUnauthorized());
    }

    @Test
    void memberAndGiftPoints() throws Exception {
        mvc.perform(auth(get("/members/me"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("REGISTERED_USER"))
                .andExpect(jsonPath("$.entitlements[0]").value("catalog:books"));
        mvc.perform(auth(get("/members/me/gift-points"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(500))
                .andExpect(jsonPath("$.pointValue.currency").value("BRL"));
    }

    // ------------------------------------------------------------ Catalog
    @Test
    void guestCanBrowseHomeAndCatalog() throws Exception {
        mvc.perform(get("/home")).andExpect(status().isOk())
                .andExpect(jsonPath("$.categories.length()").value(5))
                .andExpect(jsonPath("$.bestsellers.length()").value(10))
                .andExpect(jsonPath("$.recommended").isNotEmpty());
        mvc.perform(get("/categories")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(5));
        mvc.perform(get("/brands")).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(4));
    }

    @Test
    void productFiltersAndSorting() throws Exception {
        mvc.perform(get("/products").param("q", "austen")).andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/products").param("format", "EBOOK").param("sort", "price_asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].price.amount").value(24.9))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/products").param("minPrice", "100")).andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/products").param("categoryId", "10000000-0000-0000-0000-000000000004"))
                .andExpect(jsonPath("$.page.totalElements").value(3));
        mvc.perform(get("/products").param("sort", "bogus")).andExpect(status().isBadRequest());
        mvc.perform(get("/products").param("size", "1000")).andExpect(status().isBadRequest());
        mvc.perform(get("/products").param("categoryId", "xyz")).andExpect(status().isBadRequest());
    }

    @Test
    void brandsFilteredByCategory() throws Exception {
        mvc.perform(get("/brands").param("categoryId", "10000000-0000-0000-0000-000000000004"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Tech Press"));
    }

    @Test
    void productDetailHasEstimatedDelivery() throws Exception {
        mvc.perform(get("/products/" + MINIMALISM).param("postalCode", "01000-000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Minimalism: Live a Meaningful Life"))
                .andExpect(jsonPath("$.estimatedDeliveryDate").isNotEmpty())
                .andExpect(jsonPath("$.isbn").value("978-1-632650-13-9"));
        mvc.perform(get("/products/" + UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get("/products/not-a-uuid")).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void productsExposeOpenLibraryCoverUrls() throws Exception {
        MvcResult r = mvc.perform(get("/products").param("size", "50")).andExpect(status().isOk()).andReturn();
        JsonNode items = body(r).get("items");
        assertThat(items).hasSize(12);
        for (JsonNode p : items) {
            assertThat(p.get("coverImageUrl").asText())
                    .startsWith("https://covers.openlibrary.org/b/isbn/")
                    .endsWith("-M.jpg?default=false");
        }
    }

    @Test
    void relatedProducts() throws Exception {
        mvc.perform(get("/products/" + MINIMALISM + "/related")).andExpect(status().isOk())
                .andExpect(jsonPath("$.upSell").isArray()).andExpect(jsonPath("$.crossSell").isArray());
        mvc.perform(get("/products/" + UUID.randomUUID() + "/related")).andExpect(status().isNotFound());
    }

    @Test
    void recommendationsAreBasedOnOrderHistory() throws Exception {
        // histórico da Maria: Autoajuda (Minimalism) + Ficção Científica (Dune)
        MvcResult r = mvc.perform(auth(get("/recommendations"))).andExpect(status().isOk()).andReturn();
        JsonNode items = body(r).get("items");
        assertThat(items).isNotEmpty();
        for (JsonNode p : items) {
            assertThat(p.get("id").asText()).isNotIn(MINIMALISM, ORBIT);
            assertThat(p.get("available").asBoolean()).isTrue();
        }
        mvc.perform(get("/recommendations")).andExpect(status().isUnauthorized());
    }

    // ---------------------------------------------------------------- Cart
    @Test
    void cartLifecycle() throws Exception {
        addToCart(MINIMALISM, 1);
        addToCart(MINIMALISM, 2); // soma a quantidade
        MvcResult r = mvc.perform(auth(get("/cart"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(3))
                .andExpect(jsonPath("$.subtotal.amount").value(149.7)).andReturn();
        String itemId = body(r).get("items").get(0).get("id").asText();

        mvc.perform(patchJson("/cart/items/" + itemId, "{\"quantity\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itemCount").value(1));
        mvc.perform(patchJson("/cart/items/" + itemId, "{\"quantity\":0}")).andExpect(status().isBadRequest());
        mvc.perform(patchJson("/cart/items/" + itemId, "{\"quantity\":999}")).andExpect(status().isConflict());
        mvc.perform(auth(delete("/cart/items/" + itemId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(0));
        mvc.perform(auth(delete("/cart/items/" + itemId))).andExpect(status().isNotFound());
        addToCart(MINIMALISM, 1);
        mvc.perform(auth(delete("/cart"))).andExpect(status().isNoContent());
        mvc.perform(auth(get("/cart"))).andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void cartRejectsInvalidAndUnavailableProducts() throws Exception {
        mvc.perform(postJson("/cart/items", "{\"productId\":\"" + OUT_OF_STOCK + "\"}"))
                .andExpect(status().isConflict());
        mvc.perform(postJson("/cart/items", "{\"productId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(postJson("/cart/items", "{\"productId\":\"" + MINIMALISM + "\",\"quantity\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/cart/items", "{}")).andExpect(status().isBadRequest());
    }

    // ----------------------------------------------------------- Addresses
    @Test
    void addresses() throws Exception {
        String payload = "{\"firstName\":\"João\",\"lastName\":\"Souza\",\"line1\":\"Av. Brasil, 1\",\"city\":\"Rio\","
                + "\"state\":\"RJ\",\"postalCode\":\"20000-000\",\"country\":\"br\",\"phone\":\"+5521999990000\","
                + "\"isDefault\":true}";
        mvc.perform(postJson("/addresses", payload)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.country").value("BR")).andExpect(jsonPath("$.isDefault").value(true));
        mvc.perform(auth(get("/addresses"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].firstName").value("João")) // padrão primeiro
                .andExpect(jsonPath("$.items[1].isDefault").value(false));
        mvc.perform(postJson("/addresses", "{\"firstName\":\"X\"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isNotEmpty());
    }

    // ------------------------------------------------------------ Checkout
    @Test
    void quoteComputesTotalsWithCouponAndPoints() throws Exception {
        addToCart(MINIMALISM, 1); // 49.90 físico, abaixo do frete grátis
        mvc.perform(postJson("/checkout/quote", "{\"couponCode\":\"book10\",\"giftPointsToRedeem\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemsTotal.amount").value(49.9))
                .andExpect(jsonPath("$.tax.amount").value(2.5))              // 5%
                .andExpect(jsonPath("$.deliveryCharges.amount").value(15.0))
                .andExpect(jsonPath("$.couponDiscount.amount").value(4.99))  // 10%
                .andExpect(jsonPath("$.giftPointsDiscount.amount").value(10.0))
                .andExpect(jsonPath("$.discount.amount").value(14.99))
                .andExpect(jsonPath("$.grandTotal.amount").value(52.41));
        mvc.perform(postJson("/checkout/quote", "{\"couponCode\":\"NOPE\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_COUPON"));
        mvc.perform(postJson("/checkout/quote", "{\"couponCode\":\"EXPIRED5\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(postJson("/checkout/quote", "{\"giftPointsToRedeem\":501}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_GIFT_POINTS"));
        mvc.perform(postJson("/checkout/quote", "{\"giftPointsToRedeem\":-1}")).andExpect(status().isBadRequest());
    }

    @Test
    void quoteWithEmptyCartIs422() throws Exception {
        mvc.perform(postJson("/checkout/quote", "{}")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CART_EMPTY"));
    }

    @Test
    void ebookOnlyOrderHasNoDelivery() throws Exception {
        addToCart(SPRING_BOOT, 1); // 79.00
        mvc.perform(postJson("/checkout/quote", "{}"))
                .andExpect(jsonPath("$.deliveryCharges.amount").value(0.0))
                .andExpect(jsonPath("$.grandTotal.amount").value(82.95));
    }

    // -------------------------------------------------------------- Orders
    @Test
    void fullPurchaseFlow() throws Exception {
        addToCart(MINIMALISM, 2); // 99.80 + 4.99 imposto + 15.00 frete - 9.98 cupom - 5.00 pontos = 104.81
        JsonNode order = createOrder(",\"couponCode\":\"BOOK10\",\"giftPointsToRedeem\":50");
        String orderId = order.get("id").asText();

        assertThat(order.get("status").asText()).isEqualTo("PENDING_PAYMENT");
        assertThat(order.get("cancellable").asBoolean()).isTrue();
        assertThat(order.get("totals").get("itemsTotal").get("amount").decimalValue()).isEqualByComparingTo("99.80");
        assertThat(order.get("totals").get("grandTotal").get("amount").decimalValue()).isEqualByComparingTo("104.81");
        assertThat(order.get("giftPointsRedeemed").asInt()).isEqualTo(50);

        // carrinho esvaziado, estoque baixado e pontos debitados
        mvc.perform(auth(get("/cart"))).andExpect(jsonPath("$.itemCount").value(0));
        assertThat(jdbc.queryForObject("select stock_quantity from product where id = ?::uuid", Integer.class,
                MINIMALISM)).isEqualTo(38);
        mvc.perform(auth(get("/members/me/gift-points"))).andExpect(jsonPath("$.balance").value(450));

        // pagamento com cartão
        JsonNode confirmation = pay(orderId, "key-1", CARD_OK, 201);
        assertThat(confirmation.get("payment").get("status").asText()).isEqualTo("SUCCEEDED");
        assertThat(confirmation.get("payment").get("maskedInstrument").asText()).isEqualTo("**** **** **** 1111");
        assertThat(confirmation.get("order").get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(confirmation.toString()).doesNotContain("4111111111111111").doesNotContain("\"cvv\"");

        // idempotência: mesma chave não cobra de novo
        JsonNode again = pay(orderId, "key-1", CARD_OK, 201);
        assertThat(again.get("payment").get("id").asText()).isEqualTo(confirmation.get("payment").get("id").asText());
        assertThat(jdbc.queryForObject("select count(*) from payment where order_id = ?::uuid", Integer.class,
                orderId)).isEqualTo(1);

        // nova tentativa com outra chave em pedido já confirmado
        pay(orderId, "key-2", CARD_OK, 409);

        // consulta do pagamento e do pedido
        String paymentId = confirmation.get("payment").get("id").asText();
        mvc.perform(auth(get("/orders/" + orderId + "/payments/" + paymentId))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
        mvc.perform(auth(get("/orders/" + orderId))).andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.payment.id").value(paymentId));

        // histórico: mais recentes primeiro e filtro por status
        mvc.perform(auth(get("/orders"))).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].id").value(orderId));
        mvc.perform(auth(get("/orders")).param("status", "DELIVERED"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].id").value(PAST_ORDER));
    }

    @Test
    void orderWithInlineAddress() throws Exception {
        String address = "{\"firstName\":\"Ana\",\"lastName\":\"Lima\",\"line1\":\"Rua A\",\"city\":\"Recife\","
                + "\"state\":\"PE\",\"postalCode\":\"50000-000\",\"country\":\"BR\",\"phone\":\"+5581999990000\"}";
        addToCart(SPRING_BOOT, 1);
        mvc.perform(postJson("/orders", "{\"shippingAddress\":" + address + ",\"saveAddress\":false}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.shippingAddress.city").value("Recife"));
        mvc.perform(auth(get("/addresses"))).andExpect(jsonPath("$.items.length()").value(1)); // não salvo

        addToCart(SPRING_BOOT, 1);
        mvc.perform(postJson("/orders", "{\"shippingAddress\":" + address + ",\"saveAddress\":true}"))
                .andExpect(status().isCreated());
        mvc.perform(auth(get("/addresses"))).andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void createOrderValidations() throws Exception {
        String byAddress = "{\"shippingAddressId\":\"" + ADDRESS + "\"";
        mvc.perform(postJson("/orders", byAddress + "}"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("CART_EMPTY"));

        addToCart(MINIMALISM, 1);
        mvc.perform(postJson("/orders", "{}")).andExpect(status().isBadRequest());
        mvc.perform(postJson("/orders", "{\"shippingAddressId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(postJson("/orders", byAddress + ",\"giftPointsToRedeem\":9999}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_GIFT_POINTS"));

        // e-book de 24,90 (+ imposto = 26,15): 500 pontos valem 50,00 e excedem o total
        mvc.perform(auth(delete("/cart"))).andExpect(status().isNoContent());
        addToCart(HEARTS, 1);
        mvc.perform(postJson("/orders", byAddress + ",\"giftPointsToRedeem\":500}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("GIFT_POINTS_EXCEED_TOTAL"));
    }

    @Test
    void ordersAreIsolatedBetweenMembers() throws Exception {
        addToCart(MINIMALISM, 1);
        String orderId = createOrder("").get("id").asText();
        token = secondMemberToken();
        mvc.perform(auth(get("/orders/" + orderId))).andExpect(status().isNotFound());
        mvc.perform(auth(post("/orders/" + orderId + "/cancel"))).andExpect(status().isNotFound());
        mvc.perform(auth(get("/orders"))).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    // ------------------------------------------------------------- Payment
    @Test
    void paymentMethodsAndValidation() throws Exception {
        mvc.perform(auth(get("/payment-methods"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(4));
        addToCart(MINIMALISM, 1);
        String orderId = createOrder("").get("id").asText();

        pay(orderId, "k", "{\"method\":\"CREDIT_CARD\",\"cardNumber\":\"12\"}", 400);
        pay(orderId, "k", "{\"method\":\"CREDIT_CARD\",\"cardNumber\":\"4111111111111111\",\"nameOnCard\":\"M\","
                + "\"cvv\":\"123\",\"expiry\":\"01/2020\"}", 400);
        pay(orderId, "k", "{\"method\":\"UPI\",\"upiId\":\"invalido\"}", 400);
        pay(orderId, "k", "{\"method\":\"PIX\"}", 400);
        mvc.perform(postJson("/orders/" + orderId + "/payments", "{\"method\":\"WALLET\"}"))
                .andExpect(status().isBadRequest()); // sem Idempotency-Key
        pay(UUID.randomUUID().toString(), "k", "{\"method\":\"WALLET\"}", 404);

        JsonNode ok = pay(orderId, "upi-1", "{\"method\":\"UPI\",\"upiId\":\"maria@bank\"}", 201);
        assertThat(ok.get("payment").get("maskedInstrument").asText()).isEqualTo("maria@bank");
    }

    @Test
    void declinedPaymentIsRecordedAndOrderStaysPayable() throws Exception {
        addToCart(MINIMALISM, 1);
        String orderId = createOrder("").get("id").asText();
        String declined = CARD_OK.replace("4111111111111111", "4000000000000002");

        mvc.perform(auth(post("/orders/" + orderId + "/payments")).header("Idempotency-Key", "d1")
                        .contentType(MediaType.APPLICATION_JSON).content(declined))
                .andExpect(status().isPaymentRequired())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PAYMENT_DECLINED"));
        assertThat(jdbc.queryForObject("select status from payment where order_id = ?::uuid", String.class, orderId))
                .isEqualTo("FAILED");
        mvc.perform(auth(get("/orders/" + orderId))).andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));

        // retentativa com outro cartão funciona
        pay(orderId, "d2", CARD_OK, 201);
    }

    // -------------------------------------------------------------- Cancel
    @Test
    void cancelRefundsPaymentAndRestoresStockAndPoints() throws Exception {
        addToCart(MINIMALISM, 2);
        String orderId = createOrder(",\"giftPointsToRedeem\":100").get("id").asText();
        pay(orderId, "c1", CARD_OK, 201);

        MvcResult r = mvc.perform(postJson("/orders/" + orderId + "/cancel", "{\"reason\":\"Desisti\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.payment.status").value("REFUNDED")).andReturn();
        assertThat(body(r).get("cancelledAt").asText()).isNotBlank();
        assertThat(jdbc.queryForObject("select stock_quantity from product where id = ?::uuid", Integer.class,
                MINIMALISM)).isEqualTo(40);
        mvc.perform(auth(get("/members/me/gift-points"))).andExpect(jsonPath("$.balance").value(500));

        mvc.perform(auth(post("/orders/" + orderId + "/cancel"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_CANCELLABLE"));
        pay(orderId, "c2", CARD_OK, 409); // pedido cancelado não pode ser pago
    }

    @Test
    void cancelAfter48HoursIsRejected() throws Exception {
        addToCart(MINIMALISM, 1);
        String orderId = createOrder("").get("id").asText();
        jdbc.update("update orders set created_at = now() - interval '49 hours', "
                + "cancellable_until = now() - interval '1 hour' where id = ?::uuid", orderId);
        mvc.perform(auth(post("/orders/" + orderId + "/cancel"))).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_CANCELLABLE"));
        mvc.perform(auth(get("/orders/" + orderId))).andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"));
    }

    @Test
    void deliveredOrderCannotBeCancelled() throws Exception {
        mvc.perform(auth(post("/orders/" + PAST_ORDER + "/cancel"))).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------- Reorder
    @Test
    void reorderAddsItemsToCartRespectingStock() throws Exception {
        mvc.perform(auth(post("/orders/" + PAST_ORDER + "/reorder"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2)).andExpect(jsonPath("$.itemCount").value(2));
        mvc.perform(auth(post("/orders/" + PAST_ORDER + "/reorder"))).andExpect(jsonPath("$.itemCount").value(4));

        jdbc.update("delete from cart_item");
        jdbc.update("update product set stock_quantity = 0 where id in (?::uuid, ?::uuid)", MINIMALISM, ORBIT);
        mvc.perform(auth(post("/orders/" + PAST_ORDER + "/reorder"))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REORDER_UNAVAILABLE"));
        mvc.perform(auth(post("/orders/" + UUID.randomUUID() + "/reorder"))).andExpect(status().isNotFound());
    }

    // --------------------------------------------------------- Concorrência
    @Test
    void concurrentCheckoutsNeverOversellStock() throws Exception {
        jdbc.update("update product set stock_quantity = 1 where id = ?::uuid", MINIMALISM);
        String t1 = login(TEST_EMAIL, TEST_PASSWORD);
        String t2 = secondMemberToken();
        String otherAddress = postAs(t2, "/addresses", "{\"firstName\":\"A\",\"lastName\":\"B\",\"line1\":\"R\","
                + "\"city\":\"C\",\"state\":\"S\",\"postalCode\":\"1\",\"country\":\"BR\",\"phone\":\"1\"}")
                .get("id").asText();
        postAs(t1, "/cart/items", "{\"productId\":\"" + MINIMALISM + "\"}");
        postAs(t2, "/cart/items", "{\"productId\":\"" + MINIMALISM + "\"}");

        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        var f1 = pool.submit(() -> {
            start.await();
            return orderStatus(t1, "{\"shippingAddressId\":\"" + ADDRESS + "\"}");
        });
        var f2 = pool.submit(() -> {
            start.await();
            return orderStatus(t2, "{\"shippingAddressId\":\"" + otherAddress + "\"}");
        });
        start.countDown();
        List<Integer> codes = List.of(f1.get(), f2.get());
        pool.shutdown();

        assertThat(codes).containsExactlyInAnyOrder(201, 409);
        assertThat(jdbc.queryForObject("select stock_quantity from product where id = ?::uuid", Integer.class,
                MINIMALISM)).isZero();
        // limpeza: o pedido do segundo membro referencia um endereço que o próximo setUp remove
        jdbc.update("delete from payment where order_id <> ?::uuid", PAST_ORDER);
        jdbc.update("delete from cart_item");
    }

    /** Segundo membro (usuário comum) criado pelo cadastro; o seed só tem a Maria. */
    String secondMemberToken() throws Exception {
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Segundo Membro\",\"email\":\"segundo@example.com\",\"password\":\"Senha@1234\"}"));
        return login("segundo@example.com", "Senha@1234");
    }

    JsonNode postAs(String tkn, String url, String content) throws Exception {
        return body(mvc.perform(post(url).header("Authorization", "Bearer " + tkn)
                .contentType(MediaType.APPLICATION_JSON).content(content)).andReturn());
    }

    int orderStatus(String tkn, String content) throws Exception {
        return mvc.perform(post("/orders").header("Authorization", "Bearer " + tkn)
                .contentType(MediaType.APPLICATION_JSON).content(content)).andReturn().getResponse().getStatus();
    }
}
