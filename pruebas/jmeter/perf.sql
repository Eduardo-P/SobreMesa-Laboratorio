-- Datos de carga para G08 (plan §4.9): 60 mesas con cuenta EN_DIVISION, 8 ítems compartibles cada una, modo consumo.
-- Se ejecuta sobre la base sobremesa_perf antes de cada escenario (pruebas/jmeter/ejecutar.sh).
-- El PIN de la mesa n es el número 1000 + n (4 dígitos); el token es determinista para poder generar mesas.csv.
truncate pago, asignacion_item, comensal, item_cuenta, cuenta, turno, bitacora, mesa, plato restart identity cascade;
delete from usuario where username <> 'admin';

insert into usuario (username, password_hash, nombre, rol)
values ('mozo', '$2a$10$ZkSvpidPOkGLkKUlm0NPkuFMtKsxwBUGGwX11.mbq.hz6L1zchNlG', 'Mozo de carga', 'MOZO');

insert into mesa (numero, capacidad, token_qr)
select n, 6, 'perf' || lpad(n::text, 3, '0') || repeat('x', 36) from generate_series(1, 60) n;

insert into plato (nombre, categoria, precio_centimos, compartible) values
 ('Pollo a la brasa entero', 'Platos', 6500, true), ('Tallarín saltado', 'Platos', 2800, true),
 ('Arroz chaufa especial', 'Platos', 2600, true), ('Wantán frito (12 u.)', 'Entradas', 1800, true),
 ('Tequeños (8 u.)', 'Entradas', 1600, true), ('Jarra de chicha morada', 'Bebidas', 1000, true),
 ('Jarra de limonada', 'Bebidas', 1200, true), ('Porción de papas', 'Entradas', 1500, true);

insert into turno (estado, abierto_por, abierto_en)
select 'ABIERTO', id, now() from usuario where username = 'admin';

insert into cuenta (mesa_id, turno_id, mozo_id, estado, modo_division, pin, total_centimos, abierta_en,
                    cuenta_pedida_en, ultima_actividad_en)
select m.id, t.id, u.id, 'EN_DIVISION', 'CONSUMO', (1000 + m.numero)::text,
       (select sum(precio_centimos) from plato), now(), now(), now()
from mesa m, turno t, usuario u where u.username = 'mozo';

insert into item_cuenta (cuenta_id, plato_id, nombre, precio_centimos, compartible, estado)
select c.id, p.id, p.nombre, p.precio_centimos, true, 'SIN_ASIGNAR' from cuenta c, plato p;

analyze;
