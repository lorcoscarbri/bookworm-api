-- Dados de demonstração.
-- Usuários: maria@example.com / Senha@123 (REGISTERED_USER, 500 pontos)
--           admin@example.com / Admin@123 (STORE_ADMIN)
-- O bcrypt é gerado pelo PostgreSQL (pgcrypto), então nenhum hash fica versionado.
create extension if not exists pgcrypto;

insert into member (id, name, email, password_hash, role, entitlements, gift_points) values
 ('50000000-0000-0000-0000-000000000001', 'Maria Silva', 'maria@example.com',
  crypt('Senha@123', gen_salt('bf', 10)), 'REGISTERED_USER', 'catalog:books', 500),
 ('50000000-0000-0000-0000-000000000002', 'Admin Book Worm', 'admin@example.com',
  crypt('Admin@123', gen_salt('bf', 10)), 'STORE_ADMIN', 'catalog:books,catalog:admin', 0);

insert into category (id, name, slug) values
 ('10000000-0000-0000-0000-000000000001', 'Romance', 'romance'),
 ('10000000-0000-0000-0000-000000000002', 'Mistério', 'misterio'),
 ('10000000-0000-0000-0000-000000000003', 'Ficção Científica', 'ficcao-cientifica'),
 ('10000000-0000-0000-0000-000000000004', 'Tecnologia', 'tecnologia'),
 ('10000000-0000-0000-0000-000000000005', 'Autoajuda', 'autoajuda');

insert into brand (id, name) values
 ('20000000-0000-0000-0000-000000000001', 'ABC Publishers'),
 ('20000000-0000-0000-0000-000000000002', 'Aurora Editora'),
 ('20000000-0000-0000-0000-000000000003', 'Nova Era Books'),
 ('20000000-0000-0000-0000-000000000004', 'Tech Press');

insert into author (id, name) values
 ('30000000-0000-0000-0000-000000000001', 'Daniel Reed'),
 ('30000000-0000-0000-0000-000000000002', 'Helena Costa'),
 ('30000000-0000-0000-0000-000000000003', 'Marcos Vidal'),
 ('30000000-0000-0000-0000-000000000004', 'Ana Prado'),
 ('30000000-0000-0000-0000-000000000005', 'Julia Moreira'),
 ('30000000-0000-0000-0000-000000000006', 'Rafael Lima');

insert into product (id, title, short_description, description, isbn, format, language, price,
                     cover_image_url, stock_quantity, average_rating, copies_sold, created_at, brand_id) values
 ('40000000-0000-0000-0000-000000000001', 'The Joy of Minimalism', 'Simplifique a vida e foque no que importa.',
  'Um guia prático para reduzir o excesso e viver com intenção.', '978-0-123456-01-1', 'PAPERBACK', 'en', 49.90,
  'https://covers.bookworm.example/joy-of-minimalism.jpg', 40, 4.50, 1200, now() - interval '200 days', '20000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000002', 'Love in Lisbon', 'Um romance entre ruas e miradouros.',
  'Duas pessoas, uma cidade e um verão inesquecível.', '978-0-123456-02-8', 'PAPERBACK', 'pt-BR', 39.90,
  'https://covers.bookworm.example/love-in-lisbon.jpg', 25, 4.20, 800, now() - interval '120 days', '20000000-0000-0000-0000-000000000002'),
 ('40000000-0000-0000-0000-000000000003', 'O Segredo da Casa Azul', 'Um mistério em uma casa à beira-mar.',
  'Quando o dono da casa desaparece, só a detetive vê as pistas.', '978-0-123456-03-5', 'HARDCOVER', 'pt-BR', 69.90,
  'https://covers.bookworm.example/casa-azul.jpg', 15, 4.70, 950, now() - interval '90 days', '20000000-0000-0000-0000-000000000002'),
 ('40000000-0000-0000-0000-000000000004', 'Orbit Zero', 'Uma missão no limite do sistema solar.',
  'A tripulação da Orbit Zero descobre um sinal que muda tudo.', '978-0-123456-04-2', 'PAPERBACK', 'en', 54.90,
  'https://covers.bookworm.example/orbit-zero.jpg', 30, 4.40, 1500, now() - interval '60 days', '20000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000005', 'Clean Code in Practice', 'Boas práticas para código sustentável.',
  'Técnicas de refatoração e design para equipes de software.', '978-0-123456-05-9', 'PAPERBACK', 'en', 129.00,
  'https://covers.bookworm.example/clean-code.jpg', 20, 4.80, 2100, now() - interval '300 days', '20000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000006', 'Spring Boot na Prática', 'Construa APIs REST com Spring Boot.',
  'Do primeiro endpoint ao deploy, com PostgreSQL e testes.', '978-0-123456-06-6', 'EBOOK', 'pt-BR', 79.00,
  'https://covers.bookworm.example/spring-boot.jpg', 9999, 4.60, 700, now() - interval '30 days', '20000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000007', 'Corações Distantes', 'Cartas que atravessam o oceano.',
  'Uma história de amor contada por cartas.', '978-0-123456-07-3', 'EBOOK', 'pt-BR', 24.90,
  'https://covers.bookworm.example/coracoes-distantes.jpg', 9999, 4.00, 450, now() - interval '15 days', '20000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000008', 'A Noite dos Espelhos', 'Nada é o que parece.',
  'Um thriller psicológico em um teatro abandonado.', '978-0-123456-08-0', 'PAPERBACK', 'pt-BR', 44.90,
  'https://covers.bookworm.example/noite-dos-espelhos.jpg', 18, 4.30, 600, now() - interval '45 days', '20000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000009', 'Galáxia Perdida', 'Ópera espacial em edição de luxo.',
  'Uma frota perdida, um império em ruínas e uma última esperança.', '978-0-123456-09-7', 'HARDCOVER', 'en', 89.90,
  'https://covers.bookworm.example/galaxia-perdida.jpg', 12, 4.90, 1800, now() - interval '10 days', '20000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000010', 'Habits of Focus', 'Construa rotinas de concentração.',
  'Estratégias baseadas em evidências para trabalhar com foco.', '978-0-123456-10-3', 'EBOOK', 'en', 34.90,
  'https://covers.bookworm.example/habits-of-focus.jpg', 9999, 4.10, 900, now() - interval '5 days', '20000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000011', 'Arquitetura de APIs', 'Projete APIs que escalam.',
  'REST, eventos, versionamento e observabilidade.', '978-0-123456-11-0', 'HARDCOVER', 'pt-BR', 149.90,
  'https://covers.bookworm.example/arquitetura-apis.jpg', 8, 4.70, 500, now() - interval '3 days', '20000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000012', 'Verão em Paris', 'Esgotado: aguarde a reimpressão.',
  'Um romance leve para as férias.', '978-0-123456-12-7', 'PAPERBACK', 'pt-BR', 42.90,
  'https://covers.bookworm.example/verao-em-paris.jpg', 0, 3.90, 300, now() - interval '70 days', '20000000-0000-0000-0000-000000000002');

insert into product_author (product_id, author_id) values
 ('40000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000002'),
 ('40000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000006'),
 ('40000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000006'),
 ('40000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000005'),
 ('40000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000009', '30000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000010', '30000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000011', '30000000-0000-0000-0000-000000000006'),
 ('40000000-0000-0000-0000-000000000012', '30000000-0000-0000-0000-000000000005');

insert into product_category (product_id, category_id) values
 ('40000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000005'),
 ('40000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000002'),
 ('40000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000001'),
 ('40000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000002'),
 ('40000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000003'),
 ('40000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000005'),
 ('40000000-0000-0000-0000-000000000011', '10000000-0000-0000-0000-000000000004'),
 ('40000000-0000-0000-0000-000000000012', '10000000-0000-0000-0000-000000000001');

insert into coupon (code, percent_off, active, expires_at) values
 ('BOOK10', 10, true, null),
 ('EXPIRED5', 5, true, now() - interval '1 day');

-- Endereço e pedido histórico da Maria (para "Buy It Again" e recomendações)
insert into address (id, member_id, first_name, last_name, email, line1, line2, city, state, postal_code,
                     country, phone, default_address, saved, created_at) values
 ('70000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', 'Maria', 'Silva',
  'maria@example.com', 'Rua das Flores, 100', 'Apto 21', 'São Paulo', 'SP', '01000-000', 'BR',
  '+5511999990000', true, true, now() - interval '30 days');

insert into orders (id, member_id, status, items_total, tax, delivery_charges, coupon_code, coupon_discount,
                    gift_points_redeemed, gift_points_discount, grand_total, shipping_address_id,
                    created_at, cancellable_until, estimated_delivery_date) values
 ('60000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', 'DELIVERED',
  104.80, 5.24, 0.00, null, 0.00, 0, 0.00, 110.04, '70000000-0000-0000-0000-000000000001',
  now() - interval '10 days', now() - interval '8 days', (now() - interval '5 days')::date);

insert into order_item (id, order_id, product_id, quantity, unit_price, subtotal, estimated_delivery_date) values
 ('61000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001',
  '40000000-0000-0000-0000-000000000001', 1, 49.90, 49.90, (now() - interval '5 days')::date),
 ('61000000-0000-0000-0000-000000000002', '60000000-0000-0000-0000-000000000001',
  '40000000-0000-0000-0000-000000000004', 1, 54.90, 54.90, (now() - interval '5 days')::date);

insert into payment (id, order_id, method, status, amount, masked_instrument, gateway_transaction_id,
                     idempotency_key, created_at) values
 ('62000000-0000-0000-0000-000000000001', '60000000-0000-0000-0000-000000000001', 'CREDIT_CARD', 'SUCCEEDED',
  110.04, '**** **** **** 1111', 'txn_seed_0001', 'seed-key-0001', now() - interval '10 days');
