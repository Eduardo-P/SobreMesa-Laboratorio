-- Datos de demostracion (plan §4.9). Se cargan a pedido con scripts/cargar-datos.ps1 demo
-- Usuarios: cajero / Cajero.2026 · mozo / Mozo.2026 · mozo2 / Mozo.2026 (admin / Admin.2026 viene de V2)
insert into usuario (username, password_hash, nombre, rol) values
 ('cajero', '$2a$10$SB8XT1Pm/bKPZ827gUGBm.6ieX9TaX2./Pg1J3g5qxbcImzNK/pB6', 'Carmen Cajera', 'CAJERO'),
 ('mozo',   '$2a$10$ZkSvpidPOkGLkKUlm0NPkuFMtKsxwBUGGwX11.mbq.hz6L1zchNlG', 'Mario Mozo', 'MOZO'),
 ('mozo2',  '$2a$10$GrO5Go1VhDzP/hkj9ltk9O90WXMnPil.vZj6tW0e4EKENgAx94SnO', 'Rosa Moza', 'MOZO')
on conflict (username) do nothing;

-- 10 mesas con token de 43 caracteres (Base64 URL de 32 bytes)
insert into mesa (numero, capacidad, token_qr)
select n, case when n <= 6 then 4 else 6 end,
       rpad(translate(encode(sha256(('sobremesa-demo-mesa-' || n)::bytea), 'base64'), '+/=', '-_'), 43, 'x')
from generate_series(1, 10) n
on conflict (numero) do nothing;

-- 20 platos, 6 compartibles. DEF-03: solo se insertan los que no existen, para poder ejecutar el script más de una vez
insert into plato (nombre, categoria, precio_centimos, compartible)
select v.nombre, v.categoria, v.precio_centimos, v.compartible from (values
 ('Menú ejecutivo', 'Platos', 1500, false),
 ('Lomo saltado', 'Platos', 2800, false),
 ('Tallarín saltado', 'Platos', 2800, true),
 ('Arroz chaufa especial', 'Platos', 2600, true),
 ('Ají de gallina', 'Platos', 2200, false),
 ('Ceviche clásico', 'Platos', 3200, false),
 ('Pollo a la brasa entero', 'Platos', 6500, true),
 ('Wantán frito (12 u.)', 'Entradas', 1800, true),
 ('Papa a la huancaína', 'Entradas', 1400, false),
 ('Tequeños (8 u.)', 'Entradas', 1600, true),
 ('Sopa wantán', 'Sopas', 1700, false),
 ('Chicha morada (vaso)', 'Bebidas', 500, false),
 ('Jarra de chicha morada', 'Bebidas', 1000, true),
 ('Inca Kola 500 ml', 'Bebidas', 500, false),
 ('Agua mineral', 'Bebidas', 350, false),
 ('Cerveza Cusqueña', 'Bebidas', 1200, false),
 ('Café pasado', 'Bebidas', 600, false),
 ('Suspiro limeño', 'Postres', 1200, false),
 ('Mazamorra morada', 'Postres', 800, false),
 ('Helado (2 bolas)', 'Postres', 900, false)
) as v (nombre, categoria, precio_centimos, compartible)
where not exists (select 1 from plato p where p.nombre = v.nombre);
