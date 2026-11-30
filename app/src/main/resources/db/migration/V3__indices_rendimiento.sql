-- Mejora de G08 (ronda 2): índices en las claves foráneas que filtran por cuenta y por comensal.
-- Antes de esta migración, item_cuenta y pago se recorrían completos al filtrar por cuenta_id.
create index ix_item_cuenta_cuenta on item_cuenta (cuenta_id);
create index ix_pago_cuenta on pago (cuenta_id);
create index ix_asignacion_comensal on asignacion_item (comensal_id);
create index ix_cuenta_estado on cuenta (estado);
