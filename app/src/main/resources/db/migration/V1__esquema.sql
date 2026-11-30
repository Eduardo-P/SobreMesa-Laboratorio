-- SobreMesa · esquema inicial (plan maestro §4.4, SDD §7)
-- Todos los montos en centimos enteros (bigint).

create table usuario (
    id            bigserial primary key,
    username      varchar(40)  not null unique,
    password_hash varchar(100) not null,
    nombre        varchar(80)  not null,
    rol           varchar(10)  not null check (rol in ('MOZO', 'CAJERO', 'ADMIN')),
    activo        boolean      not null default true,
    creado_en     timestamptz  not null default now()
);

create table mesa (
    id        bigserial primary key,
    numero    integer     not null unique check (numero > 0),
    capacidad integer     not null check (capacidad between 1 and 30),
    token_qr  varchar(43) not null unique,
    activa    boolean     not null default true
);

create table plato (
    id              bigserial primary key,
    nombre          varchar(80) not null,
    categoria       varchar(40) not null,
    precio_centimos bigint      not null check (precio_centimos > 0),
    compartible     boolean     not null default false,
    activo          boolean     not null default true
);

create table turno (
    id          bigserial primary key,
    estado      varchar(10) not null check (estado in ('ABIERTO', 'CERRADO')),
    abierto_por bigint      not null references usuario (id),
    abierto_en  timestamptz not null,
    cerrado_por bigint references usuario (id),
    cerrado_en  timestamptz
);
-- RN-13: solo un turno ABIERTO a la vez
create unique index ux_turno_abierto on turno (estado) where estado = 'ABIERTO';

create table cuenta (
    id                  bigserial primary key,
    mesa_id             bigint      not null references mesa (id),
    turno_id            bigint      not null references turno (id),
    mozo_id             bigint      not null references usuario (id),
    estado              varchar(12) not null check (estado in ('ABIERTA', 'EN_DIVISION', 'EN_PAGO', 'PAGADA', 'CERRADA', 'ANULADA')),
    modo_division       varchar(8) check (modo_division in ('CONSUMO', 'IGUALES')),
    numero_partes       integer,
    pin                 varchar(8),
    total_centimos      bigint      not null default 0,
    abierta_en          timestamptz not null,
    cuenta_pedida_en    timestamptz,
    ultima_actividad_en timestamptz not null,
    pagada_en           timestamptz,
    cerrada_en          timestamptz,
    cerrada_por         bigint references usuario (id),
    version             bigint      not null default 0
);
-- RN-14: una sola cuenta viva por mesa
create unique index ux_cuenta_viva_por_mesa on cuenta (mesa_id) where estado not in ('CERRADA', 'ANULADA');

create table item_cuenta (
    id              bigserial primary key,
    cuenta_id       bigint      not null references cuenta (id),
    plato_id        bigint      not null references plato (id),
    nombre          varchar(80) not null,
    precio_centimos bigint      not null check (precio_centimos > 0),
    compartible     boolean     not null,
    estado          varchar(12) not null check (estado in ('SIN_ASIGNAR', 'ASIGNADO', 'PAGADO')),
    version         bigint      not null default 0
);

create table comensal (
    id        bigserial primary key,
    cuenta_id bigint      not null references cuenta (id),
    alias     varchar(20) not null,
    orden     integer     not null,
    creado_en timestamptz not null,
    unique (cuenta_id, alias)
);

create table asignacion_item (
    id          bigserial primary key,
    item_id     bigint  not null references item_cuenta (id),
    comensal_id bigint  not null references comensal (id),
    congelada   boolean not null default false,
    unique (item_id, comensal_id)
);

create table pago (
    id               bigserial primary key,
    cuenta_id        bigint      not null references cuenta (id),
    comensal_id      bigint      not null references comensal (id),
    medio            varchar(10) not null check (medio in ('PASARELA', 'EFECTIVO')),
    monto_centimos   bigint      not null check (monto_centimos > 0),
    propina_centimos bigint      not null default 0 check (propina_centimos >= 0),
    partes           integer,
    estado           varchar(14) not null check (estado in ('INICIADO', 'POR_CONFIRMAR', 'APROBADO', 'CONFIRMADO', 'RECHAZADO')),
    referencia       varchar(40),
    creado_en        timestamptz not null,
    resuelto_en      timestamptz,
    resuelto_por     bigint references usuario (id)
);

create table bitacora (
    id         bigserial primary key,
    usuario_id bigint references usuario (id),
    accion     varchar(40)  not null,
    entidad    varchar(30)  not null,
    entidad_id bigint,
    motivo     varchar(200),
    detalle    varchar(400),
    creado_en  timestamptz  not null
);
