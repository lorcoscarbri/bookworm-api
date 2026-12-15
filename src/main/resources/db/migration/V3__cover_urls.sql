-- Catálogo com livros reais, para que as capas da Open Library existam (os ISBNs do seed original eram
-- fictícios e a Open Library responde 404 para eles). Preço, estoque, formato, categoria e IDs não mudam.
--
-- A capa vem de https://covers.openlibrary.org pelo ISBN. O parâmetro default=false faz a API responder 404
-- quando não há capa (sem ele devolve um GIF de 1 pixel), o que permite à interface exibir uma capa de reserva.

-- Autores reais. Os 6 IDs existentes são reaproveitados e entram 4 novos, para cada livro ter o autor correto.
update author set name = 'Joshua Fields Millburn' where id = '30000000-0000-0000-0000-000000000001';
update author set name = 'Jane Austen'            where id = '30000000-0000-0000-0000-000000000002';
update author set name = 'Agatha Christie'        where id = '30000000-0000-0000-0000-000000000003';
update author set name = 'Frank Herbert'          where id = '30000000-0000-0000-0000-000000000004';
update author set name = 'James Clear'            where id = '30000000-0000-0000-0000-000000000005';
update author set name = 'Robert C. Martin'       where id = '30000000-0000-0000-0000-000000000006';

insert into author (id, name) values
 ('30000000-0000-0000-0000-000000000007', 'Craig Walls'),
 ('30000000-0000-0000-0000-000000000008', 'Gillian Flynn'),
 ('30000000-0000-0000-0000-000000000009', 'William Gibson'),
 ('30000000-0000-0000-0000-000000000010', 'Martin Kleppmann'),
 ('30000000-0000-0000-0000-000000000011', 'Charlotte Brontë');

-- Autoria correta (substitui as ligações arbitrárias do seed)
delete from product_author;
insert into product_author (product_id, author_id) values
 ('40000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000001'), -- Minimalism
 ('40000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000002'), -- Pride and Prejudice
 ('40000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000003'), -- Orient Express
 ('40000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000004'), -- Dune
 ('40000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000006'), -- Clean Code
 ('40000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000007'), -- Spring in Action
 ('40000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000002'), -- Persuasion
 ('40000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000008'), -- Gone Girl
 ('40000000-0000-0000-0000-000000000009', '30000000-0000-0000-0000-000000000009'), -- Neuromancer
 ('40000000-0000-0000-0000-000000000010', '30000000-0000-0000-0000-000000000005'), -- Atomic Habits
 ('40000000-0000-0000-0000-000000000011', '30000000-0000-0000-0000-000000000010'), -- DDIA
 ('40000000-0000-0000-0000-000000000012', '30000000-0000-0000-0000-000000000011'); -- Jane Eyre

update product set title = 'Minimalism: Live a Meaningful Life', isbn = '978-1-632650-13-9',
       short_description = 'Simplifique a vida e foque no que importa.',
       description = 'Um guia prático para reduzir o excesso e viver com intenção.'
 where id = '40000000-0000-0000-0000-000000000001';

update product set title = 'Pride and Prejudice', isbn = '978-0-141439-51-8',
       short_description = 'O clássico romance de Elizabeth Bennet e Mr. Darcy.',
       description = 'Humor, orgulho e preconceito na Inglaterra do século XIX.'
 where id = '40000000-0000-0000-0000-000000000002';

update product set title = 'Murder on the Orient Express', isbn = '978-0-062693-66-2',
       short_description = 'Hercule Poirot investiga um crime em um trem parado pela neve.',
       description = 'Um assassinato, doze suspeitos e uma das reviravoltas mais famosas da literatura policial.'
 where id = '40000000-0000-0000-0000-000000000003';

update product set title = 'Dune', isbn = '978-0-441172-71-9',
       short_description = 'A saga épica de Paul Atreides no planeta Arrakis.',
       description = 'Política, religião e ecologia em um dos maiores clássicos da ficção científica.'
 where id = '40000000-0000-0000-0000-000000000004';

update product set title = 'Clean Code', isbn = '978-0-132350-88-4',
       short_description = 'Manual de boas práticas para código sustentável.',
       description = 'Técnicas de refatoração e design para equipes de software.'
 where id = '40000000-0000-0000-0000-000000000005';

update product set title = 'Spring in Action', isbn = '978-1-617294-94-5',
       short_description = 'Construa aplicações com o ecossistema Spring.',
       description = 'Do primeiro endpoint ao deploy, com Spring Boot, persistência e testes.'
 where id = '40000000-0000-0000-0000-000000000006';

update product set title = 'Persuasion', isbn = '978-0-141439-68-6',
       short_description = 'Um reencontro, uma segunda chance.',
       description = 'O último romance completo de Jane Austen.'
 where id = '40000000-0000-0000-0000-000000000007';

update product set title = 'Gone Girl', isbn = '978-0-307588-37-1',
       short_description = 'Nada é o que parece.',
       description = 'Um thriller psicológico sobre um casamento e um desaparecimento.'
 where id = '40000000-0000-0000-0000-000000000008';

update product set title = 'Neuromancer', isbn = '978-0-441569-59-5',
       short_description = 'O romance que definiu o cyberpunk.',
       description = 'Um hacker, uma IA e uma última missão no ciberespaço.'
 where id = '40000000-0000-0000-0000-000000000009';

update product set title = 'Atomic Habits', isbn = '978-0-735211-29-2',
       short_description = 'Construa bons hábitos e quebre os ruins.',
       description = 'Estratégias baseadas em evidências para melhorar 1% ao dia.'
 where id = '40000000-0000-0000-0000-000000000010';

update product set title = 'Designing Data-Intensive Applications', isbn = '978-1-449373-32-0',
       short_description = 'Projete sistemas de dados confiáveis e escaláveis.',
       description = 'Armazenamento, replicação, consistência e processamento de dados em larga escala.'
 where id = '40000000-0000-0000-0000-000000000011';

update product set title = 'Jane Eyre', isbn = '978-0-141441-14-6',
       short_description = 'Esgotado: aguarde a reimpressão.',
       description = 'Um clássico gótico sobre independência e amor.'
 where id = '40000000-0000-0000-0000-000000000012';

update product
   set cover_image_url = 'https://covers.openlibrary.org/b/isbn/' || replace(isbn, '-', '') || '-M.jpg?default=false'
 where isbn is not null;
